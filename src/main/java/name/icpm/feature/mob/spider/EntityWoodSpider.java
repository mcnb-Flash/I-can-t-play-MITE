package name.icpm.feature.mob.spider;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

/**
 * R196 {@code EntityWoodSpider}（木蛛，1.12.2 移植）。
 *
 * <p>R196：{@code EntityWoodSpider extends EntityArachnid}（scaling 0.6）。
 * 数值：maxHealth 6 / movementSpeed 0.8 / attackDamage 1.0；日间不和平；
 * 命中使目标中毒 I（240 tick）；黑寡妇继承本类并将毒效升级为 IV（960 tick）。</p>
 */
public class EntityWoodSpider extends EntityArachnid {

    public EntityWoodSpider(World world) {
        super(world, 0.6F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(6.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.8D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1.0D);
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
                if (this.getClass() == EntityWoodSpider.class) {
                    elb.addPotionEffect(new PotionEffect(MobEffects.POISON, 240, 0));
                } else if (this.isBlackWidowSpider()) {
                    elb.addPotionEffect(new PotionEffect(MobEffects.POISON, 960, 0));
                }
            }
            return true;
        }
        return false;
    }
}
