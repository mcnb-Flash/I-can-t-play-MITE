package name.icpm.mixin;

import name.icpm.common.ICPMHealProgressManager;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 处理原版回血：
 * 1. ICPM 自定义回血（经 ICPMHealProgressManager 授权）→ 正常生效；
 * 2. 生命回复效果（Regeneration）→ 增加 25% 回血间隔（每 5 次放行 4 次）；
 * 3. 原版饱食度回血 → 取消。
 */
@Mixin(LivingEntity.class)
public abstract class DisableVanillaHealingForgeMixin {

    @Unique
    private int icpm$regenHealCounter = 0;

    @Inject(method = "heal", at = @At("HEAD"), cancellable = true)
    private void icpm$onHeal(float amount, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player player)) {
            return;
        }
        // ICPM 授权回血：放行
        if (ICPMHealProgressManager.INSTANCE.isMitHealing()) {
            return;
        }
        // Regeneration 效果：增加 25% 回血间隔（每 5 次跳过 1 次）
        if (player.hasEffect(MobEffects.REGENERATION)) {
            icpm$regenHealCounter++;
            if (icpm$regenHealCounter % 5 == 0) {
                icpm$regenHealCounter = 0;
                ci.cancel();
            }
            return;
        }
        // 原版饱食度回血：取消
        ci.cancel();
    }
}
