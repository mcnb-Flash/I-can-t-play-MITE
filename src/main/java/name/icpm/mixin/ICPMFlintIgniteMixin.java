package name.icpm.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;

import name.icpm.feature.flint.ICPMFlintHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 手持打火石右键动物点燃（原 ASM HEAD_CANCEL_WITH_VALUE，改 mixin）。
 *
 * <p>钩子返回非 null（SUCCESS）= 取消原交互并点燃；返回 null = 放行原版交互。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMFlintIgniteMixin {

    @Inject(method = "interactOn", at = @At("HEAD"), cancellable = true)
    private void icpm$interactOn(Entity target, EnumHand hand, CallbackInfoReturnable<EnumActionResult> cir) {
        EnumActionResult result = ICPMFlintHooks.onInteractOn((EntityPlayer) (Object) this, target, hand);
        if (result != null) {
            cir.setReturnValue(result);
            cir.cancel();
        }
    }
}
