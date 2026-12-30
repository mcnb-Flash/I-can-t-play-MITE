package name.icpm.feature.moon;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * ICPM 血月全群系降雨（R196：血月日主世界全群系下雨）的 ASM 钩子体。
 *
 * <p>对应 1.20.1/Fabric 端 {@code ICPMPrecipitationMixin}（注入 {@code Level.precipitationAt}
 * 返回处：主世界 + 血月日 + 原判定 NONE → 改为 RAIN）。</p>
 *
 * <p><b>1.12.2 接线</b>：由 coremod 的 ASM 钩子（{@code MethodHook.retModify}）织入
 * {@code World.isRainingAt(BlockPos)} 的返回处——把返回值替换为
 * {@code onIsRainingAt(World 实例, 原返回值, BlockPos)} 的结果。</p>
 *
 * <p>原版 {@code isRainingAt} 末尾返回 {@code biome.canRain()}；本钩子在「原判定为 false 且主世界血月日」时
 * 翻转为 true（全群系降雨），其余情况沿用原判定。</p>
 */
public final class ICPMPrecipitationHooks {

    private ICPMPrecipitationHooks() {
    }

    /**
     * 钩子（ASM RETURN_MODIFY）：注入器实际压栈顺序为 {@code [实例, 原返回值, 参数...]}，
     * 故钩子签名必须是 {@code (World 实例, boolean 原值, BlockPos) -> boolean}。
     */
    public static boolean onIsRainingAt(World world, boolean original, BlockPos pos) {
        if (original) {
            return true;
        }
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return false; // 仅主世界
        }
        // R196：血月日全群系降雨
        return ICPMMoonPhase.isBloodMoon(world);
    }
}
