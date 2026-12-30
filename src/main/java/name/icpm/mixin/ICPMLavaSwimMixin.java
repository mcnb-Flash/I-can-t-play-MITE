package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import name.icpm.feature.mob.elemental.EntityEarthElemental;
import name.icpm.feature.mob.elemental.EntityFireElemental;

/**
 * R196 岩浆中的移动系数（{@code EntityLivingBase.java:1570-1578}）。
 *
 * <p>原文：
 * <pre>
 * this.moveFlying(par1, par2, this instanceof EntityFireElemental || this instanceof EntityEarthElemental
 *                              ? 0.1f
 *                              : (!this.isHarmedByLava() ? 0.05f : 0.02f));
 * </pre>
 * 即<b>火元素与土元素在岩浆里几乎和在地上一样利索（0.1）</b>，抗火生物 0.05，其余 0.02。
 * 这正是「火元素泡在岩浆里追人」能成立的前提，不能因为「只是移动速度」就省掉。
 *
 * <p>1.12.2 的 {@code travel} 里岩浆分支固定写死 {@code moveRelative(0.02F, ...)}，
 * 故用 {@code @Redirect} 替换该调用，并在运行时按 {@code isInLava()} 分流
 * （水分支调用时 {@code isInLava()} 为 false，仍走原值）。
 *
 * <p>口径：R196 {@code isHarmedByLava()} 在 1.12.2 无对应，用 {@code isImmuneToFire()} 近似。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMLavaSwimMixin {

    @Redirect(method = "travel",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/entity/EntityLivingBase;moveRelative(FFFF)V"))
    private void icpm$lavaMoveFriction(EntityLivingBase self, float strafe, float up, float forward, float friction) {
        if (self.isInLava() && !self.isInWater()) {
            if (self instanceof EntityFireElemental || self instanceof EntityEarthElemental) {
                friction = 0.1F;
            } else if (self.isImmuneToFire()) {
                friction = 0.05F;
            }
        }
        self.moveRelative(strafe, up, forward, friction);
    }
}
