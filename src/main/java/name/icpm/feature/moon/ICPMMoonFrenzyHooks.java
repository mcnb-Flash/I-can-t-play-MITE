package name.icpm.feature.moon;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

/**
 * ICPM 血月狂暴（Moon Frenzy）：血月夜给所有敌对怪物（EntityMob）附加 力量 I + 速度 I，
 * 每 40 tick 由 Mixin 调用一次；末影人豁免（R196 {@code EntityEnderman.isFrenzied()} 恒返 false）。
 *
 * <p>参考实现：Fabric 主树 {@code ICPMMoonFrenzyMixin} / 1.20.1 {@code LivingEntityMoonFrenzyForgeMixin}
 * （均为「血月夜 + EntityMob + 非 EnderMan → 力量/速度 I」）。
 *
 * <p><b>R196 判决源与平台口径（非跳过）</b>：
 * R196 实际狂暴是 {@code EntityMob.isFrenzied() => worldObj.isBloodMoon(true)} 驱动
 * {@code attackEntityAsMob} 加 +50% 基础攻击力（EntityMob.java:73-75/127-129）与受击粒子染色
 * （EntityLivingBase.java:506），并非药水。本移植沿用项目其他两树的「药水近似」表达，故与 R196 原始
 * 数值行为存在取舍（已记录，非跳过）。触发条件（血月夜 / 末影人豁免）与 R196 一致。
 */
public final class ICPMMoonFrenzyHooks {

    private ICPMMoonFrenzyHooks() {
    }

    /**
     * 血月狂暴施加逻辑（由 Mixin 在 {@code EntityLivingBase.onLivingUpdate} HEAD 每 40 tick 调用）。
     *
     * @param self  当前实体（已是 EntityLivingBase）
     * @param world 所在世界（需主世界；非主世界 {@code isBloodMoonNight} 返回 false 自然跳过）
     */
    public static void applyFrenzyIfBloodMoon(EntityLivingBase self, World world) {
        if (!(self instanceof EntityMob) || self instanceof EntityEnderman) {
            return;
        }
        if (world == null || world.isRemote) {
            return;
        }
        if (!ICPMMoonPhase.isBloodMoonNight(world)) {
            return;
        }
        if (self.getActivePotionEffect(MobEffects.STRENGTH) == null) {
            self.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 120, 0));
        }
        if (self.getActivePotionEffect(MobEffects.SPEED) == null) {
            self.addPotionEffect(new PotionEffect(MobEffects.SPEED, 120, 0));
        }
    }
}
