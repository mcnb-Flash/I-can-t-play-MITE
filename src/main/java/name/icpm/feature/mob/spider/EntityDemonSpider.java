package name.icpm.feature.mob.spider;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

/**
 * R196 {@code EntityDemonSpider}（恶魔蛛，1.12.2 移植）。
 *
 * <p>R196：{@code EntityDemonSpider extends EntityArachnid}（scaling 1.0）。
 * maxHealth 18 / attackDamage 5；日间不和平；命中附加毒 II（480）+ 缓速 V（50）；
 * 免疫火与熔岩（isHarmedByFire / isHarmedByLava 均返回 false）；经验值 ×3；
 * 吐丝间隔 200 tick（继承自基类 getTicksBetweenWebThrows 的恶魔蛛分支）。</p>
 */
public class EntityDemonSpider extends EntityArachnid {

    public EntityDemonSpider(World world) {
        super(world, 1.0F);
        // R196 isHarmedByFire()：免疫着火。1.12.2 中 isImmuneToFire() 是 final，
        // 由 protected boolean isImmuneToFire 字段驱动，故直接置字段（同下 attackEntityFrom 双保险）。
        this.isImmuneToFire = true;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(18.0D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
    }

    @Override
    public boolean peacefulDuringDay() {
        return false;
    }

    @Override
    public boolean attackEntityAsMob(Entity entityIn) {
        if (super.attackEntityAsMob(entityIn)) {
            if (entityIn instanceof EntityLivingBase) {
                EntityLivingBase elb = (EntityLivingBase) entityIn;
                elb.addPotionEffect(new PotionEffect(MobEffects.POISON, 480, 0));
                elb.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 50, 5));
            }
            return true;
        }
        return false;
    }

    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 3;
    }

    /** R196 isHarmedByLava()：免疫熔岩（火/熔岩伤害一并拦截）。isImmuneToFire 字段已置 true 覆盖块伤害；
     * 此处显式拦截 fire 类 DamageSource（含熔岩）再调 super 保留护甲/药水等逻辑。 */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source.isFireDamage()) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }
}
