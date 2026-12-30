package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;

import name.icpm.feature.fall.ICPMFragileLandingHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 脆弱落地（原 ASM CALL_REDIRECT，改 mixin @Redirect）。
 *
 * <p>重定向 EntityLivingBase.fall(FF)V 内部对 attackEntityFrom(DamageSource,F)Z 的调用：
 * 玩家经 EntityPlayer.fall → super.fall 同样命中，一处改动即覆盖玩家与生物。
 * 钩子内再次调用 self.attackEntityFrom —— 该调用位于钩子体内、不在被重定向的 fall() 内，故无递归。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMFragileLandingMixin {

    @Redirect(method = "fall", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"))
    private boolean icpm$fragileLanding(EntityLivingBase self, DamageSource source, float amount) {
        return ICPMFragileLandingHooks.onFallAttack(self, source, amount);
    }
}
