package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;

import name.icpm.feature.curse.ICPMCurseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 食物禁忌（原 ASM HEAD_CANCEL_IF，改 mixin）。
 *
 * <p>canEat 返回 boolean：取消 → 返回默认值 false = 不能吃（HEAD_CANCEL_IF 等价语义）。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMCurseCanEatMixin {

    @Inject(method = "canEat", at = @At("HEAD"), cancellable = true)
    private void icpm$canEat(boolean ignoreHunger, CallbackInfoReturnable<Boolean> cir) {
        if (ICPMCurseHooks.onCanEat((EntityPlayer) (Object) this, ignoreHunger)) {
            cir.cancel();
        }
    }
}
