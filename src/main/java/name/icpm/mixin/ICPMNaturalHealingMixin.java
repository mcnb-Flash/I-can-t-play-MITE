package name.icpm.mixin;

import name.icpm.feature.heal.ICPMNaturalHealing;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 生物通用自愈（{@code EntityLivingBase.java:1838-1841}）。
 *
 * <p>R196 把它写在 {@code onLivingUpdate()} 的<b>第一句</b>，1.12.2 对应
 * {@code func_70636_d}/{@code onLivingUpdate()V}，故注入 HEAD —— 时机完全一致
 * （都在跳跃计时器/位置插值之前）。
 *
 * <p>不能用 Forge 的 {@code LivingUpdateEvent}：那个事件由 {@code EntityLivingBase.onLivingUpdate}
 * 内的钩子触发，位置在方法中段，且对 {@code EntityPlayer} 也会触发，
 * 仍要自己排除玩家 —— 与其猜位置，不如直接钉在被移植代码的同一行。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMNaturalHealingMixin {

    @Inject(method = "onLivingUpdate()V", at = @At("HEAD"))
    private void icpm$naturalHealing(CallbackInfo ci) {
        ICPMNaturalHealing.tick((EntityLivingBase) (Object) this);
    }
}
