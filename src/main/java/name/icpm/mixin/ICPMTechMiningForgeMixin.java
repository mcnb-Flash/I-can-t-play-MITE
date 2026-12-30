package name.icpm.mixin;

import name.icpm.common.ICPMWorldEvil;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 世界恶意「技术不佳」挖掘惩罚（Forge 1.20.1 移植）。
 *
 * 对应 Fabric 的 ICPMTechMiningMixin：在 BlockBehaviour.getDestroyProgress 的 RETURN 处，
 * 将 ICPM 自算的挖掘进度乘以 ICPMWorldEvil.penaltyFactor()（<1 时减速），真实延长破坏所需 tick 数。
 *
 * 与 ICPMToolRulesForgeMixin 的协作：后者在 HEAD 处 cancel 并按 R196 工具规则自算返回值，
 * RETURN 注入仍会触发（取 cancel 后的返回值），故此处缩放的是 ICPM 运算后的最终结果。
 */
@Mixin(BlockBehaviour.class)
public class ICPMTechMiningForgeMixin {

    @Inject(method = "getDestroyProgress", at = @At("RETURN"), cancellable = true, require = 1)
    private void icpm$slowMining(BlockState state, Player player, BlockGetter level, BlockPos pos,
                                 CallbackInfoReturnable<Float> cir) {
        if (player == null || player.isCreative()) {
            return;
        }
        float factor = ICPMWorldEvil.INSTANCE.penaltyFactor();
        float v = cir.getReturnValueF();
        // 零硬度方块原版返回 Infinity，乘惩罚前必须排除（Infinity×factor 无碍，但 ×0 会 NaN）。
        if (factor < 1.0f && v > 0.0f && !Float.isInfinite(v) && !Float.isNaN(v)) {
            cir.setReturnValue(v * factor);
        }
    }
}
