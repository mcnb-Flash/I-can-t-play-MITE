package name.icpm.mixin;

import name.icpm.feature.taming.ICPMHorseTamingHooks;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 野马受击 temper -10 + 开启逆反窗口（原 ASM RETURN 钩，改 mixin）。
 *
 * <p>挂 {@code AbstractHorse.attackEntityFrom(DamageSource, float)}（描述符带全参消除歧义）。
 * 仅未驯服、服务端、非远程的马在玩家近战伤害下生效（逻辑见 ICPMHorseTamingHooks.onAttackReturn）。
 */
@Mixin(AbstractHorse.class)
public abstract class ICPMHorseTamingAttackMixin {

    @Inject(method = "attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z", at = @At("RETURN"))
    private void icpm$horseTamingAttack(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ICPMHorseTamingHooks.onAttackReturn((AbstractHorse) (Object) this, source, amount);
    }
}
