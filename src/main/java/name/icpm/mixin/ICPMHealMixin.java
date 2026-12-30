package name.icpm.mixin;

import name.icpm.feature.heal.ICPMHealHooks;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 回血规则（原 ASM HEAD_CANCEL_IF，改 mixin）。
 *
 * <p>取消玩家在非和平难度的自然回血，但放行 ICPM 授权回血 / 生命恢复药水 / 和平难度。
 * 仅对 EntityPlayer 生效（逻辑见 ICPMHealHooks.onHeal）。mob 的回血不受影响。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMHealMixin {

    @Inject(method = "heal(F)V", at = @At("HEAD"), cancellable = true)
    private void icpm$healGate(float healAmount, CallbackInfo ci) {
        if (ICPMHealHooks.onHeal((EntityLivingBase) (Object) this, healAmount)) {
            ci.cancel();
        }
    }
}
