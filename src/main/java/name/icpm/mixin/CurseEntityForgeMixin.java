package name.icpm.mixin;

import name.icpm.ICPMEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;

/**
 * 诅咒——LivingEntity 层被动（Forge 1.20.1）。
 *
 * <p>仅保留「女巫诅咒豁免牛奶/死亡清除」分支：removeAllEffects 时保留 witch_curse
 * （R196 语义：仅杀施咒女巫 / 去咒药水可解除，牛奶不是解咒捷径）。
 *
 * <p>注：「无法奔跑(CANNOT_RUN)」的 setSprinting 拦截已由 {@code CurseRunForgeMixin} 在 Forge 端实现，
 * 此处不再重复，避免双注入冲突。
 */
@Mixin(LivingEntity.class)
public abstract class CurseEntityForgeMixin {

    @Inject(method = "removeAllEffects", at = @At("HEAD"), cancellable = true)
    private void icpm$curseImmuneToPurge(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        MobEffectInstance curse = self.getEffect(ICPMEffects.INSTANCE.getWITCH_CURSE().get());
        if (curse == null) {
            return; // 未中咒走原版
        }
        boolean removedAny = false;
        for (MobEffectInstance inst : new ArrayList<>(self.getActiveEffects())) {
            if (inst.getEffect().equals(ICPMEffects.INSTANCE.getWITCH_CURSE().get())) {
                continue;
            }
            if (self.removeEffect(inst.getEffect())) {
                removedAny = true;
            }
        }
        cir.setReturnValue(removedAny);
        cir.cancel();
    }
}
