package name.icpm.feature.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;

import name.icpm.feature.cubic.EntityMiteMagmaCube;
import name.icpm.feature.mob.elemental.EntityEarthElemental;
import name.icpm.feature.mob.elemental.EntityFireElemental;
import name.icpm.feature.mob.silverfish.EntityNetherspawn;

/**
 * R196 雪球命中伤害表（{@code EntitySnowball.onImpact}，{@code EntitySnowball.java:37-66}）。
 *
 * <p>原文：
 * <pre>
 * if (hit instanceof EntityBlaze || hit instanceof EntityFireElemental)   { damage = 3.0f; hit.causeQuenchEffect(); }
 * else if (hit instanceof EntityMagmaCube || hit instanceof EntityNetherspawn) { damage = 2.0f; hit.causeQuenchEffect(); }
 * else                                                                   { damage = 1.0f; }
 * hit.attackEntityFrom(new Damage(causeThrownDamage(this, thrower), damage));
 * if (hit.isBurning()) { hit.causeQuenchEffect(); if (Math.random() &lt; 0.5) hit.extinguish(); }
 * else if (hit instanceof EntityEarthElemental &amp;&amp; ((EntityEarthElemental)hit).isMagma()) {
 *     ((EntityEarthElemental)hit).convertToNormal(true);
 * }
 * </pre>
 *
 * <p>1.12.2 原版雪球对非烈焰人只有 <b>0 点</b>伤害（{@code EntitySnowball.onImpact} 里
 * {@code i} 默认为 0），这张表把「1 点」补回来 —— 也是 R196 雪球能当武器用的原因。
 *
 * <p>{@code causeQuenchEffect()}（{@code Entity.java:1063-1065}）是
 * {@code entityFX(steam_with_hiss)}：一团蒸汽 + 一声嘶响。1.12.2 用
 * {@code CLOUD} 粒子配 {@code BLOCK_FIRE_EXTINGUISH} 近似（R196 的
 * {@code EnumEntityFX} 是自有特效枚举，无对应播发通道）。
 */
public final class ICPMSnowballImpact {

    private ICPMSnowballImpact() {
    }

    public static boolean hit(EntitySnowball snowball, Entity target, DamageSource source) {
        float damage;
        if (target instanceof EntityBlaze || target instanceof EntityFireElemental) {
            damage = 3.0F;
            quench(target);
        } else if (target instanceof EntityMagmaCube || target instanceof EntityMiteMagmaCube
                || target instanceof EntityNetherspawn) {
            damage = 2.0F;
            quench(target);
        } else {
            damage = 1.0F;
        }
        boolean result = target.attackEntityFrom(source, damage);

        if (target.isBurning()) {
            quench(target);
            if (target.world.rand.nextFloat() < 0.5F) {
                target.extinguish();
            }
        } else if (target instanceof EntityEarthElemental && ((EntityEarthElemental) target).isMagma()) {
            ((EntityEarthElemental) target).convertToNormal(true);
        }
        return result;
    }

    /** R196 {@code Entity.causeQuenchEffect()}。 */
    private static void quench(Entity entity) {
        for (int i = 0; i < 8; ++i) {
            entity.world.spawnParticle(EnumParticleTypes.CLOUD,
                    entity.posX + (entity.world.rand.nextDouble() - 0.5D) * (double) entity.width,
                    entity.posY + entity.world.rand.nextDouble() * (double) entity.height,
                    entity.posZ + (entity.world.rand.nextDouble() - 0.5D) * (double) entity.width,
                    0.0D, 0.02D, 0.0D);
        }
        entity.world.playSound(null, entity.posX, entity.posY, entity.posZ,
                SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.NEUTRAL,
                0.5F, 2.6F + (entity.world.rand.nextFloat() - entity.world.rand.nextFloat()) * 0.8F);
    }
}
