package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityWitch;

import name.icpm.feature.curse.ICPMWitchHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 女巫施加诅咒（原 ASM HEAD 钩，改 mixin）。
 */
@Mixin(EntityWitch.class)
public abstract class ICPMWitchCurseMixin {

    @Inject(method = "attackEntityWithRangedAttack", at = @At("HEAD"))
    private void icpm$witchCurse(EntityLivingBase target, float damage, CallbackInfo ci) {
        ICPMWitchHooks.onRangedAttack((EntityWitch) (Object) this, target, damage);
    }
}
