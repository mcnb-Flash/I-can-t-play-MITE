package name.icpm.feature.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;

import name.icpm.feature.cubic.EntityCubic;
import name.icpm.feature.mob.elemental.EntityFireElemental;

/**
 * R196 受击反击（{@code EntityLiving.onMeleeAttacked}，{@code EntityLiving.java:1564-1586}）。
 *
 * <p>原文：
 * <pre>
 * if (!attacker.isHoldingItemThatPreventsHandDamage()) {
 *     float chance = 0.0f, amount = 1.0f;
 *     if (this instanceof EntityCubic) {                       // 胶质体必反
 *         chance = 1.0f;
 *         amount = ((EntityCubic)this).getAttackStrengthMultiplierForType();
 *     }
 *     if (this instanceof EntityFireElemental || this instanceof EntityBlaze) {
 *         chance = 1.0f;                                       // 火/烈焰人必反，1 点
 *     } else if (this.getTarget() == attacker &amp;&amp; !attacker.canOnlyPerformWeakStrike()) {
 *         chance = 0.125f;                                     // 被自己锁定的目标打，12.5%
 *     }
 *     if (rand.nextFloat() &lt; chance) {
 *         attacker.attackEntityFrom(new Damage(DamageSource.causeMobDamage(this).setHandDamage(), amount));
 *     }
 * }
 * </pre>
 *
 * <p>注意两个 {@code if} 是<b>并列</b>的：胶质体先拿「尺寸倍率」，再看第二个条件。
 * 火元素与烈焰人走 {@code else if} 的第一支，所以「是不是自己锁定的目标」对它们不生效。
 *
 * <p>1.12.2 无 {@code onMeleeAttacked}，等价注入点在 {@code EntityLivingBase.attackEntityFrom}
 * 的 RETURN（见 {@code ICPMBackDamageMixin}），条件是「近战」：
 * {@code immediateSource == trueSource} 且是活体 —— 投射物/爆炸/火焰的 immediate 与 true 不同源。
 *
 * <p>不可移植项：{@code isHoldingItemThatPreventsHandDamage()} 在 1.12.2 无对应概念
 * （本项目在 {@code ICPMPlayerAttackMixin} 里也记录了同一处口径）。
 */
public final class ICPMBackDamage {

    private ICPMBackDamage() {
    }

    public static void onMeleeAttacked(EntityLivingBase victim, DamageSource source) {
        if (victim == null || source == null) {
            return;
        }
        Entity immediate = source.getImmediateSource();
        Entity trueSource = source.getTrueSource();
        if (!(trueSource instanceof EntityLivingBase) || immediate != trueSource) {
            return;
        }
        EntityLivingBase attacker = (EntityLivingBase) trueSource;
        if (attacker == victim) {
            return;
        }

        float chance = 0.0F;
        float amount = 1.0F;
        if (victim instanceof EntityCubic) {
            chance = 1.0F;
            amount = (float) ((EntityCubic) victim).getAttackStrengthMultiplierForType();
        }
        if (victim instanceof EntityFireElemental || victim instanceof EntityBlaze) {
            chance = 1.0F;
        } else if (victim instanceof EntityLiving
                && ((EntityLiving) victim).getAttackTarget() == attacker
                && !canOnlyPerformWeakStrike(attacker)) {
            chance = 0.125F;
        }
        if (victim.getRNG().nextFloat() < chance) {
            attacker.attackEntityFrom(DamageSource.causeMobDamage(victim), amount);
        }
    }

    /**
     * R196 {@code EntityPlayer.canOnlyPerformWeakStrike()}（{@code EntityPlayer.java:2654-2658}）：
     * 血 &lt; 2 / 无食物能量 / 攻击力 &lt; 1 —— 三者任一即可。
     *
     * <p>与 {@code ICPMPlayerAttackMixin.icpm$canOnlyPerformWeakStrike} 同源；那边是 mixin 内私有方法，
     * 这里为了给反击判定复用再写一份，两处必须保持一致。
     */
    public static boolean canOnlyPerformWeakStrike(EntityLivingBase entity) {
        if (entity.getHealth() < 2.0F) {
            return true;
        }
        if (entity instanceof EntityPlayer) {
            net.minecraft.util.FoodStats stats = ((EntityPlayer) entity).getFoodStats();
            if (stats.getFoodLevel() <= 0 && stats.getSaturationLevel() <= 0.0F) {
                return true;
            }
        }
        return entity.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() < 1.0D;
    }
}
