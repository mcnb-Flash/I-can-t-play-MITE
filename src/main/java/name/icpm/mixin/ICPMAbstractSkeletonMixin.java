package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.projectile.EntityArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.arrow.EntityMITEArrow;
import name.icpm.feature.arrow.ICPMArrows;
import name.icpm.feature.underworld.EntityLongdead;
import name.icpm.feature.underworld.EntityLongdeadGuardian;

/**
 * R196 {@code EntitySkeleton.java:184,212,293}：普通骷髅射锈铁箭、长死者射古代金属箭，
 * 且 {@code EntityArrow.java:363-374} 对骷髅射出的箭设伤害下限
 * {@code item_arrow.getDamage()*2 + 2}，长死者 {@code +2}、长死者守卫 {@code +3}。
 *
 * <p>1.12.2 的 {@code AbstractSkeleton.getArrow(float)} 是全部骷髅系射箭的统一出口
 * （{@code EntityAIAttackRangedBow} 调用），在此返回 {@link EntityMITEArrow} 即可同时覆盖
 * 玩家持弓以外的一切骷髅射箭。世界对象直接取 {@code Entity.world}（public），不影子化字段。</p>
 */
@Mixin(AbstractSkeleton.class)
public abstract class ICPMAbstractSkeletonMixin {

    @Inject(method = "getArrow(F)Lnet/minecraft/entity/projectile/EntityArrow;",
            at = @At("HEAD"), cancellable = true)
    private void icpm$spawnMiteArrow(float charge, CallbackInfoReturnable<EntityArrow> cir) {
        EntityLivingBase self = (EntityLivingBase) (Object) this;
        if (self.world == null || self.world.isRemote) {
            return;
        }
        ICPMArrows.Type type = self instanceof EntityLongdead
                ? ICPMArrows.Type.ANCIENT_METAL
                : ICPMArrows.Type.RUSTED_IRON;
        // R196 EntitySkeleton.java:293：velocity = 1.6f，launcher_was_enchanted = false
        EntityMITEArrow arrow = new EntityMITEArrow(self.world, self, type, 1.6F, false);
        float minDamage = type.getDamage() * 2.0F + 2.0F;
        if (self.getClass() == EntityLongdeadGuardian.class) {
            minDamage += 3.0F;
        } else if (self instanceof EntityLongdead) {
            minDamage += 2.0F;
        }
        arrow.setMinDamage(minDamage);
        arrow.setEnchantmentEffectsFromEntity(self, charge);
        cir.setReturnValue(arrow);
    }
}
