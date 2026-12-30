package name.icpm.mixin;

import net.minecraft.server.management.PlayerInteractionManager;

import name.icpm.feature.reach.ICPMPlayerReachHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 方块交互 reach 钳制（原 ASM RETURN_MODIFY，改 mixin）。
 *
 * <p>1.12.2 单一 reach：按方块值 2.75 钳制（持工具/武器 +0.75；创造/旁观不限制）。
 */
@Mixin(PlayerInteractionManager.class)
public abstract class ICPMBlockReachMixin {

    @Inject(method = "getBlockReachDistance", at = @At("RETURN"), cancellable = true)
    private void icpm$blockReach(CallbackInfoReturnable<Double> cir) {
        double original = cir.getReturnValueD();
        cir.setReturnValue(ICPMPlayerReachHooks.onGetBlockReach((PlayerInteractionManager) (Object) this, original));
    }
}
