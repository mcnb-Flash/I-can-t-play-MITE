package name.icpm.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import name.icpm.feature.combat.ICPMSnowballImpact;

/**
 * R196 雪球伤害表（{@code EntitySnowball.java:37-66}）。
 *
 * <p>1.12.2 的 {@code onImpact} 只对烈焰人给 3 点、其余 0 点；R196 是
 * 「火/烈焰人 3、岩浆怪/下界蠹虫 2、其它 1」，并且附带淬火、熄灭、把岩浆态土元素打回普通态。
 * 这里直接改写到 {@code Entity.attackEntityFrom} 的那一次调用上，其余流程（粒子、setDead）保持原样。
 */
@Mixin(EntitySnowball.class)
public abstract class ICPMSnowballMixin {

    @Redirect(method = "onImpact",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"))
    private boolean icpm$snowballDamage(Entity target, DamageSource source, float amount) {
        return ICPMSnowballImpact.hit((EntitySnowball) (Object) this, target, source);
    }
}
