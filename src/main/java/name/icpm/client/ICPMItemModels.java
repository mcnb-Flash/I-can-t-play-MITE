package name.icpm.client;

import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.ICPM;

/**
 * ICPM 物品模型注册（1.12.2）。
 *
 * <p><b>为什么必须显式注册</b>：1.12.2 的物品渲染走 {@code ItemModelMesher}，它的映射表
 * 只由 {@link ModelLoader#setCustomModelResourceLocation} 填充（内部转调 {@code registerItemVariants}）。
 * 没人调用 → {@code getItemModel} 返回 null → 最终回退 {@code ModelManager.getMissingModel()}，
 * 也就是玩家看到的黑紫棋盘格。
 *
 * <p><b>为什么方块物品不受影响</b>：{@code ItemBlock} 的模型由 {@code ModelBakery} 从
 * {@code blockstates/<name>.json} 的 {@code inventory} 变体自动装配，不依赖本类。
 * 这正是「铜矿石等方块贴图正常、纯物品全黑紫」的差异来源。
 *
 * <p><b>挂载时机</b>：{@link ModelRegistryEvent} 是 Forge 提供的唯一合法窗口
 * （preInit 之后、模型烘焙之前）。因此本类由 {@code ICPM} 构造器经 {@code proxy} 提前注册到总线，
 * 不能等到 init 阶段 —— 那时烘焙已经开始，再注册不会生效。
 *
 * <p><b>为什么跳过 ItemBlock</b>：它们已由 blockstate 自动接管；再注册一次会与
 * {@code blockstates/*.json} 的 {@code inventory} 变体抢同一份 ModelResourceLocation，
 * 在没有该变体的方块上反而会变成 missing model。
 *
 * <p>模型文件解析规则：{@code ModelResourceLocation(icpm:xxx, "inventory")} →
 * 无 blockstate 时回退到 {@code assets/icpm/models/item/xxx.json}，所以模型名必须等于注册名。
 */
@SideOnly(Side.CLIENT)
public final class ICPMItemModels {

    private ICPMItemModels() {
    }

    /** 为所有 icpm 资源域的纯物品挂上 {@code <注册名>#inventory} 模型。 */
    @SubscribeEvent
    public static void onModelRegistry(ModelRegistryEvent event) {
        int registered = 0;
        int skipped = 0;
        for (ResourceLocation key : Item.REGISTRY.getKeys()) {
            if (!ICPM.MOD_ID.equals(key.getNamespace())) {
                continue;
            }
            Item item = Item.REGISTRY.getObject(key);
            if (item == null) {
                continue;
            }
            if (item instanceof ItemBlock) {
                // 方块物品由 blockstates 自动装配，不在此处注册
                skipped++;
                continue;
            }
            // 有子型的物品按 meta 逐个注册（R196 ItemGelatinousSphere：5 色胶质球）
            if (item == name.icpm.feature.throwable.ICPMThrowables.GELATINOUS_SPHERE) {
                for (int meta = 0; meta < name.icpm.feature.throwable.ItemGelatinousSphere.NAMES.length; ++meta) {
                    ModelLoader.setCustomModelResourceLocation(item, meta,
                            new ModelResourceLocation(new ResourceLocation(ICPM.MOD_ID,
                                    "gelatinous_sphere_" + name.icpm.feature.throwable.ItemGelatinousSphere.NAMES[meta]),
                                    "inventory"));
                    registered++;
                }
                continue;
            }
            ModelLoader.setCustomModelResourceLocation(item, 0,
                    new ModelResourceLocation(key, "inventory"));
            registered++;
        }
        ICPM.LOGGER.info("[ICPM] 物品模型注册完成：{} 个（跳过 {} 个方块物品，走 blockstates）",
                registered, skipped);
    }
}
