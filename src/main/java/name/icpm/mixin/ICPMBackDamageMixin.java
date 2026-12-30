package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.combat.ICPMBackDamage;

/**
 * R196 受击反击（{@code EntityLiving.onMeleeAttacked}）。
 *
 * <p>1.12.2 没有「被近战命中后的回调」，最贴近的时机是 {@code attackEntityFrom} 正常返回之后：
 * 只有真的吃下伤害（返回 true）才可能反击 —— R196 的 {@code onMeleeAttacked} 也是由
 * {@code EntityMob.attackEntityAsMob} 在「已造成伤害」的分支里调的。
 *
 * <p>「近战」由 {@link ICPMBackDamage#onMeleeAttacked} 内部判定
 * （immediateSource == trueSource 且为活体），投射物与爆炸不触发。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMBackDamageMixin {

    @Inject(method = "attackEntityFrom", at = @At("RETURN"))
    private void icpm$backDamage(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) {
            return;
        }
        ICPMBackDamage.onMeleeAttacked((EntityLivingBase) (Object) this, source);
    }
}
