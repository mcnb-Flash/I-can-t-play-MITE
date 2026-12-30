package name.icpm.feature.slime;

import net.minecraft.entity.monster.EntitySlime;

import java.lang.reflect.Method;

/**
 * ICPM 史莱姆燃烧时不分裂（R196 忠实移植）的 ASM 钩子体。
 *
 * 对应 1.20.1 端 {@code SlimeNoFireSplitForgeMixin}（注入 Slime.remove()，燃烧时先 setSize(1) 使分裂条件不成立）。
 *
 * <p><b>1.12.2 差异</b>：1.12.2 的 {@code EntitySlime.setDead()} 里就是分裂逻辑：
 * {@code for (int j = 0; j < getSlimeSize(); ++j) { createInstance(); setSlimeSize(1); ... }}
 * —— 故把尺寸置 0（{@code setSlimeSize(0, true)}）即可让循环次数为 0，**完全不分裂**，
 * 随后仍执行 {@code super.setDead()} 正常死亡（比 1.20.1 的「置 1 只生成 1 只」更贴近 R196 的「不分裂」）。
 *
 * <p>{@code setSlimeSize(int, boolean)} 是 protected（钩子类不在 {@code net.minecraft.entity.monster} 包内，
 * 无法直接调用），故用反射调用。
 */
public final class ICPMSlimeHooks {

    private static Method setSlimeSizeMethod;
    private static boolean reflectReady;

    private ICPMSlimeHooks() {
    }

    /**
     * 钩子（HEAD，注入 EntitySlime.setDead()）：燃烧中的史莱姆 → 尺寸置 0，不分裂。
     *
     * 钩子签名：{@code (EntitySlime 实例) -> void}
     */
    public static void onSetDead(EntitySlime slime) {
        if (slime == null || !slime.isBurning()) {
            return;
        }
        if (slime.getSlimeSize() <= 1) {
            return; // 本来就是最小个体，无分裂可言
        }
        setSlimeSize(slime, 0);
        org.apache.logging.log4j.LogManager.getLogger("ICPM-Debug")
                .info("[ICPM-Debug] 燃烧史莱姆分裂已拦截：size={} -> 0", slime.getSlimeSize());
    }

    /**
     * 反射调用 protected 的 setSlimeSize(int, boolean)（自检也用它）。
     *
     * <p>运行期方法名随环境不同，必须兼容两种：
     * <ul>
     *   <li>开发环境（gradle runServer / runClient，FML 已反混淆）：MCP 名 {@code setSlimeSize}</li>
     *   <li>发布 jar / 正式客户端（运行期是 SRG 名）：{@code func_70799_a}
     *       （见 {@code mcp_stable/39/methods.csv}：func_70799_a,setSlimeSize）</li>
     * </ul>
     * 原代码只写死 MCP 名 → 在正式客户端（史莱姆死亡分裂触发反射时）抛
     * {@code NoSuchMethodException}。故先试 MCP 名，失败回退 SRG 名，两者必中其一。
     */
    public static void setSlimeSize(EntitySlime slime, int size) {
        try {
            if (!reflectReady) {
                try {
                    setSlimeSizeMethod = EntitySlime.class.getDeclaredMethod("setSlimeSize", int.class, boolean.class);
                } catch (NoSuchMethodException e1) {
                    setSlimeSizeMethod = EntitySlime.class.getDeclaredMethod("func_70799_a", int.class, boolean.class);
                }
                setSlimeSizeMethod.setAccessible(true);
                reflectReady = true;
            }
            setSlimeSizeMethod.invoke(slime, size, Boolean.TRUE);
        } catch (Exception e) {
            throw new RuntimeException("[ICPM] 史莱姆尺寸反射调用失败", e);
        }
    }
}
