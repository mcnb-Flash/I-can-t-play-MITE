package name.icpm.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import name.icpm.feature.reach.ICPMPlayerReachHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 近战距离闸门（原 ASM HEAD_CANCEL_IF，改 mixin）。
 *
 * <p>attackTargetEntityWithCurrentItem(Entity) 为 void：取消 = 超出 R196 近战距离，本次攻击作废。
 * 与 ICPMPlayerAttackMixin（@ModifyArgs 改伤害）并存于该方法：若本闸门取消，原方法体被跳过，
 * 伤害 INVOKE 不执行，无副作用。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMMeleeReachMixin {

    @Inject(method = "attackTargetEntityWithCurrentItem", at = @At("HEAD"), cancellable = true)
    private void icpm$meleeReach(Entity target, CallbackInfo ci) {
        if (ICPMPlayerReachHooks.onAttack((EntityPlayer) (Object) this, target)) {
            ci.cancel();
        }
    }
}
