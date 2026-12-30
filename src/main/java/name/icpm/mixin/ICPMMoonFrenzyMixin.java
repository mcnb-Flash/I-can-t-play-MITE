package name.icpm.mixin;

import name.icpm.feature.moon.ICPMMoonFrenzyHooks;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 血月狂暴（Moon Frenzy）：血月夜给敌对怪物附加 力量 I + 速度 I，末影人豁免。
 *
 * <p><b>注入点</b>：{@code EntityLivingBase.onLivingUpdate()} 的 HEAD（SRG = {@code func_70626_be}）。
 * Monster 未覆写 tick/onLivingUpdate，统一在 EntityLivingBase 层拦截所有活体即可覆盖全体怪物；
 * 末影人豁免由 {@link ICPMMoonFrenzyHooks#applyFrenzyIfBloodMoon} 的 instanceof 判定保证。
 *
 * <p>每 40 tick 检查一次（与 Fabric / 1.20.1 两树一致），避免每 tick 重复 addPotionEffect。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMMoonFrenzyMixin {

    @Inject(method = "onLivingUpdate", at = @At("HEAD"))
    private void icpm$bloodMoonFrenzy(CallbackInfo ci) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        if (self.ticksExisted % 40 != 0) {
            return;
        }
        ICPMMoonFrenzyHooks.applyFrenzyIfBloodMoon(self, self.world);
    }
}
