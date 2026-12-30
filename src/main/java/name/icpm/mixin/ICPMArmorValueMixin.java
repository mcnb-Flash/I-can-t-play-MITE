package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 护甲值替换（R196 线性减伤）—— 非玩家实体路径。
 *
 * <p><b>注入点</b>：{@code EntityLivingBase.applyArmorCalculations(DamageSource, float)} 的 HEAD
 * （{@code cancellable + setReturnValue} 完全接管；SRG 名 = {@code func_70655_b}）。
 *
 * <p><b>为什么玩家不走这里</b>：1.12.2 的 {@code EntityPlayer.damageEntity} 是整体覆写，
 * 护甲用 {@code ISpecialArmor.ArmorProperties.applyArmor} 自管，<b>不调用</b>
 * {@code applyArmorCalculations}。玩家路径由 {@code ICPMPlayerDamageMixin} 接管
 * （R196 护甲 + 抗性 + 装盾格挡减半），见该类注释。
 *
 * <p>R196 用线性减法（部件数 × 材质保护 ÷ 24 × 耐久损伤因子）替代原版百分比曲线，
 * 完整公式见 {@link name.icpm.feature.armor.ICPMArmorValueHooks}。抗性在 R196 体系里是
 * 平面防护、已并入总防护；原版百分比抗性由 ICPMPotionDefenseMixin 中和，避免重复减免。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMArmorValueMixin {

    @Inject(method = "applyArmorCalculations", at = @At("HEAD"), cancellable = true)
    private void icpm$miteArmorAbsorb(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(name.icpm.feature.armor.ICPMArmorValueHooks.computeR196Damage(
                (EntityLivingBase) (Object) this, source, amount));
        cir.cancel();
    }
}
