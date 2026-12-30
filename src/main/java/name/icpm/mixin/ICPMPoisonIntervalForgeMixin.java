package name.icpm.mixin;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 Potion：中毒实际生效间隔 = 100 >> amplifier（I=100t / II=50t / III=25t）。
 * 1.20.1 原版大约每 ~25t 一次，与 R196 不符。复用原版伤害量（performEffect 攻击 1.0f），
 * 仅把「是否在本 tick 应用」改成 R196 间隔（duration % interval == 0）。
 *
 * 注意：1.20.1 official 映射下 MobEffects.POISON 直接是 MobEffect（非 Holder），无需 .value()。
 * 1.20.1 里「本 tick 是否生效」的判定方法叫 isDurationEffectTick(int,int)（1.20.5+ 才改名
 * shouldApplyEffectTickThisTick）；参数顺序同为 (duration, amplifier)，沿用 1.21 名会静默跳过注入。
 */
@Mixin(MobEffect.class)
public abstract class ICPMPoisonIntervalForgeMixin {

    @Inject(method = "isDurationEffectTick", at = @At("HEAD"), cancellable = true)
    private void icpm$poisonInterval(int duration, int amplifier, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this != (Object) MobEffects.POISON) {
            return; // 非中毒：交回原版逻辑
        }
        int interval = Math.max(1, 100 >> amplifier);
        cir.setReturnValue(duration % interval == 0);
        cir.cancel();
    }
}
