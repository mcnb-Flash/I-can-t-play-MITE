package name.icpm.mixin;

import name.icpm.feature.health.ICPMHealthHooks;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 最大生命值机制（原 ASM RETURN_MODIFY，改 mixin）。
 *
 * <p>原版 getMaxHealth() 为 final，无法子类覆盖，故 RETURN 注入改写返回值。
 * 仅 EntityPlayer 返回按经验等级缩放的上限；其余实体保持原版 maxHealth 属性。
 * 逻辑见 ICPMHealthHooks.onGetMaxHealth。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMMaxHealthMixin {

    @Inject(method = "getMaxHealth()F", at = @At("RETURN"), cancellable = true)
    private void icpm$maxHealth(CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(ICPMHealthHooks.onGetMaxHealth((EntityLivingBase) (Object) this, cir.getReturnValueF()));
    }
}
