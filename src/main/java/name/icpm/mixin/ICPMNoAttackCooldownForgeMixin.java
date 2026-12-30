package name.icpm.mixin;

import name.icpm.common.ICPMConfig;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 1.6.4「无攻击速度（无攻击冷却）」—— 可配置开关（config/icpm.json: {@code noAttackCooldown}，默认 true）。
 *
 * <p>1.21 链路（已反汇编核实）：{@code Player.getAttackStrengthScale(float)} 返回 0~1 充能值，
 * 攻击伤害按该值缩放；1.6.4 完全无冷却，每次点击都按满伤害结算。
 * 直接让 {@code getAttackStrengthScale} 恒返回 {@code 1.0F}（满充能）。
 * 关掉开关（{@code noAttackCooldown=false}）时本注入不生效，恢复现代版攻击冷却。
 */
@Mixin(Player.class)
public abstract class ICPMNoAttackCooldownForgeMixin {

    /** 满充能：恒返回 1.0f（等价于"每次挥击都等满了再打"）。 */
    @Inject(method = "getAttackStrengthScale", at = @At("HEAD"), cancellable = true, require = 1)
    private void icpm$noAttackCooldown(float adjustTicks, CallbackInfoReturnable<Float> cir) {
        if (ICPMConfig.INSTANCE.isNoAttackCooldownEnabled()) {
            cir.setReturnValue(1.0F);
        }
    }
}
