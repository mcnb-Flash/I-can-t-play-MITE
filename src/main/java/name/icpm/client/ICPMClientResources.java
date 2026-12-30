package name.icpm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResourcePack;
import net.minecraftforge.fml.client.FMLFileResourcePack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.util.List;

/**
 * ICPM 客户端资源域手动注册（B 方案）。
 *
 * <p>背景：本模组以 {@code FMLCorePlugin}(coremod) + {@code FMLCorePluginContainsFMLMod:true}
 * 方式加载，coremod 极早被加载，导致 Forge 在 {@code FMLClientHandler.beginMinecraftLoading}
 * 遍历 {@code Loader.getModList()} 注入各 mod 的 {@code FMLFileResourcePack} 时，icpm 的
 * {@code ModContainer} 因时序尚未就位 → {@code assets/icpm} 资源域未被注册。
 * 后果：{@code models/}、{@code textures/}、{@code lang/} 全部丢失 → 创造栏紫黑方块、
 * 贴图错位、物品名回退为注册键。</p>
 *
 * <p>本类在 {@code FMLInitializationEvent}（客户端）调用：此时所有 mod 已被发现，icpm 的
 * {@code ModContainer} 必然存在。把本模组 jar 作为 {@link FMLFileResourcePack} 注入
 * {@link Minecraft} 的 {@code defaultResourcePacks} 列表（运行期 SRG 字段名
 * {@code field_110449_ao}，开发环境回退 {@code defaultResourcePacks}），随后
 * {@link Minecraft#refreshResources()} 重建资源/模型/贴图管理器，使 icpm 资源域生效。</p>
 *
 * <p><b>健壮性</b>：全程 try/catch 静默；若同名 pack 已被 Forge 注册则跳过（幂等），
 * 任何反射失败都不中断游戏启动。</p>
 */
public final class ICPMClientResources {

    private static final Logger LOGGER = LogManager.getLogger("ICPM");

    private static final String MOD_ID = "icpm";
    /** 运行期（玩家游戏内）经 Forge 去混淆后的 SRG 字段名。 */
    private static final String SRG_FIELD = "field_110449_ao";
    /** 开发环境（ForgeGradle 应用 MCP 映射）字段名，作为回退。 */
    private static final String MCP_FIELD = "defaultResourcePacks";

    private ICPMClientResources() {
    }

    /** 把 icpm 资源包注册进客户端资源列表并刷新资源管理器。 */
    @SuppressWarnings("unchecked")
    public static void register() {
        try {
            Minecraft mc = Minecraft.getMinecraft();

            ModContainer icpm = null;
            for (ModContainer c : Loader.instance().getModList()) {
                if (MOD_ID.equals(c.getModId())) {
                    icpm = c;
                    break;
                }
            }
            if (icpm == null) {
                LOGGER.warn("[ICPM] 未在 Loader.getModList() 中找到 icpm 容器，跳过资源域注册");
                return;
            }

            IResourcePack pack = new FMLFileResourcePack(icpm);
            Field field = resolveField(mc.getClass());
            if (field == null) {
                LOGGER.warn("[ICPM] 无法解析 Minecraft.defaultResourcePacks 字段，跳过资源域注册");
                return;
            }
            field.setAccessible(true);
            List<IResourcePack> packs = (List<IResourcePack>) field.get(mc);

            // 去重：若同名 pack 已被 Forge 注册则不重复添加
            final String ourName = pack.getPackName();
            boolean already = false;
            for (IResourcePack p : packs) {
                if (p instanceof FMLFileResourcePack
                        && ourName.equals(((FMLFileResourcePack) p).getPackName())) {
                    already = true;
                    break;
                }
            }
            if (!already) {
                packs.add(pack);
                LOGGER.info("[ICPM] 已手动注册 icpm 资源域（FMLFileResourcePack: {}）", ourName);
            } else {
                LOGGER.info("[ICPM] icpm 资源域已被 Forge 注册，无需重复添加");
            }

            // 重建资源（模型/贴图/语言）管理器，使 icpm 资源域立即生效
            mc.refreshResources();
            LOGGER.info("[ICPM] 已刷新客户端资源管理器");
        } catch (Throwable t) {
            // 任何反射/资源失败都静默忽略，绝不中断游戏启动
            LOGGER.warn("[ICPM] 资源域注册异常（已忽略）：{}", t.getMessage());
        }
    }

    /**
     * 解析 Minecraft.defaultResourcePacks 字段。
     * 注意：本 1.12.2 Forge 运行期 MC 类是 MCP 名（FML 做 Srg2Mcp 反 remap，见 build.gradle 注释），
     * 故运行期字段名是 {@link #MCP_FIELD}；{@link #SRG_FIELD} 仅作其它环境/旧 jar 的兼容回退。
     */
    private static Field resolveField(Class<?> clazz) {
        for (String name : new String[]{MCP_FIELD, SRG_FIELD}) {
            try {
                return clazz.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // 尝试下一个候选名
            }
        }
        return null;
    }
}
