package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM：中和原版抗性药水的<b>百分比</b>减免。
 *
 * <p><b>注入点</b>：{@code EntityLivingBase.applyPotionDamageCalculations(DamageSource, float)}
 * （SRG 名 = {@code func_70672_c}）。
 *
 * <p>R196 的抗性是<b>平面</b>防护（+(amp+1)×5，已并入总防护，见
 * {@link name.icpm.feature.armor.ICPMArmorValueHooks#getTotalProtectionOfPotionEffects}），
 * 若保留原版百分比减免就会重复减免两次 → 此处把原版结果中和为原值。
 *
 * @author ICPM
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMPotionDefenseMixin {

    @Inject(method = "applyPotionDamageCalculations", at = @At("HEAD"), cancellable = true)
    private void icpm$undoVanillaResistance(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(amount);
    }
}
