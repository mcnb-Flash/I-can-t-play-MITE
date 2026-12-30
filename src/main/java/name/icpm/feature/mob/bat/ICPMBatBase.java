package name.icpm.feature.mob.bat;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;

import name.icpm.feature.mob.ICPMMobPrey;

/**
 * R196 改过的 {@code EntityBat}（{@code EntityBat.java:1-376}）中，吸血蝙蝠 / 夜翼共用的部分。
 *
 * <p>R196 把「追击猎物」「体型系数」「实体碰撞」都加在原版 {@code EntityBat} 上，
 * 所以 {@code EntityVampireBat} / {@code EntityNightwing} 各自只有 99 / 107 行的薄壳。
 * 1.12.2 的 {@link EntityBat} 没有这些改动，本类把它们集中落地，子类只写各自差异。</p>
 *
 * <p>逐条对照：</p>
 * <ul>
 *   <li>{@code :60-67} {@code getScaleFactor()} = 巨蝠 2.0 / 其余 1.0，
 *       {@code updateSize()} = 0.5×0.9 乘系数；</li>
 *   <li>{@code :70-72} 音量 ×0.1×系数；</li>
 *   <li>{@code :95-97} 不可被推；</li>
 *   <li>{@code :108-113} 只有吸血蝙蝠 / 夜翼才做实体碰撞（普通蝙蝠的该方法为空）；</li>
 *   <li>{@code :115-120} maxHealth = 3×系数；{@code EntityVampireBat.preysUpon} 的 attackDamage = 1×系数；</li>
 *   <li>{@code :216-219} 有攻击目标时不挂墙；</li>
 *   <li>{@code :253-272} 有目标时飞行向量改指向猎物眼睛，每 20 tick 加 ±0.5 的三维扰动；</li>
 *   <li>{@code :121-129} 经验：普通蝙蝠 0 / 吸血 5 / 巨蝠 10 / 夜翼 10（子类覆写）；</li>
 *   <li>子类各自 {@code getMaxSpawnedInChunk()} = 8。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：1.12.2 的 {@code EntityBat.onUpdate()} 把飞行向量算在
 * {@code super.onUpdate()} 之后，且 {@code spawnPosition} 是 private，无法像 R196 那样
 * 直接替换目标点。本端改为在 {@code onUpdate()} 末尾用同一公式
 * （{@code :270-272}）覆盖 {@code motionX/Y/Z}，数值与顺序等价。</p>
 */
public abstract class ICPMBatBase extends EntityBat {

    protected int attackCooldown;
    protected float attackWaverX;
    protected float attackWaverY;
    protected float attackWaverZ;

    protected ICPMBatBase(World world) {
        super(world);
        this.updateSize();
    }

    /** R196 {@code EntityBat.getScaleFactor() :60-62}。 */
    public float getScaleFactor() {
        return this.isGiantSized() ? 2.0F : 1.0F;
    }

    /** R196 {@code EntityBat.isGiantSized() :364-366}（由 {@code instanceof} 判定）。 */
    public boolean isGiantSized() {
        return this instanceof EntityGiantVampireBat;
    }

    /** R196 {@code EntityBat.updateSize() :64-67}。 */
    public void updateSize() {
        float scale = this.getScaleFactor();
        this.setSize(0.5F * scale, 0.9F * scale);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(3.0D * this.getScaleFactor());
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(1.0D * this.getScaleFactor());
    }

    /** R196 {@code EntityBat.getSoundVolume :70-72}。 */
    @Override
    protected float getSoundVolume() {
        return super.getSoundVolume() * 0.1F * this.getScaleFactor();
    }

    /** R196 {@code EntityBat.canBePushed :95-97}。 */
    @Override
    public boolean canBePushed() {
        return false;
    }

    /**
     * R196 {@code EntityBat.collideWithNearbyEntities :108-113}：
     * 普通蝙蝠不碰撞，吸血蝙蝠 / 夜翼才走原版的实体碰撞链路。
     * 1.12.2 的 {@code EntityBat} 该方法是空实现（javap 实证），故此处手动复刻。
     */
    @Override
    protected void collideWithNearbyEntities() {
        List<Entity> nearby = this.world.getEntitiesWithinAABBExcludingEntity(this,
                this.getEntityBoundingBox().grow(0.2D, 0.0D, 0.2D));
        for (Entity entity : nearby) {
            if (!entity.isDead) {
                this.collideWithEntity(entity);
            }
        }
    }

    /** R196 {@code onUpdate_} 的冷却与「每 20 tick 找 32 格内最近猎物」。 */
    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (this.attackCooldown > 0) {
            --this.attackCooldown;
        }
        if (this.world.isRemote) {
            return;
        }
        if (this.ticksExisted % 20 == 0) {
            this.setAttackTarget(ICPMMobPrey.getClosestPrey(this, 32.0D, true, false,
                    new ICPMMobPrey.PreyPredicate() {
                        @Override
                        public boolean preysUpon(Entity target) {
                            return ICPMBatBase.this.preysUpon(target);
                        }
                    }));
        }
    }

    /** R196 {@code EntityBat.updateAITasks :241-272}：有目标时改写飞行向量。 */
    @Override
    public void onUpdate() {
        super.onUpdate();
        if (this.ticksExisted % 20 == 0) {
            this.attackWaverX = this.rand.nextFloat() - 0.5F;
            this.attackWaverY = this.rand.nextFloat() - 0.5F;
            this.attackWaverZ = this.rand.nextFloat() - 0.5F;
        }
        EntityLivingBase target = this.getAttackTarget();
        if (target == null || this.world.isRemote) {
            return;
        }
        // R196 :216-219：有攻击目标时不挂墙
        if (this.getIsBatHanging()) {
            this.setIsBatHanging(false);
        }
        double eyeY = target.posY + (double) target.getEyeHeight();
        if (eyeY + (double) this.attackWaverY >= 0.5D) {
            double dx = target.posX + (double) this.attackWaverX - this.posX;
            double dy = eyeY + (double) this.attackWaverY - this.posY;
            double dz = target.posZ + (double) this.attackWaverZ - this.posZ;
            this.motionX += (Math.signum(dx) * 0.5D - this.motionX) * 0.1D;
            this.motionY += (Math.signum(dy) * 0.7D - this.motionY) * 0.1D;
            this.motionZ += (Math.signum(dz) * 0.5D - this.motionZ) * 0.1D;
        }
    }

    /** 两个子类的猎物判据相同（R196 各自 {@code preysUpon} 逐字一致）。 */
    protected boolean preysUpon(Entity target) {
        return ICPMMobPrey.preysUponPlayerAnimalVillager(target);
    }

    /**
     * R196 {@code EntityMob.attackEntityAsMob(this, entity)} 静态辅助的等价实现。
     *
     * <p><b>必须覆写</b>：1.12.2 的 {@code EntityLivingBase.attackEntityAsMob} 只做
     * {@code setLastAttackedEntity} 然后 {@code ireturn 0}（javap -c 实证），真正造成伤害的
     * 覆写在 {@code EntityMob} 里；蝙蝠继承的是 {@code EntityAmbientCreature}，
     * 直接调用会永远返回 false。此处按 1.12.2 {@code EntityMob.attackEntityAsMob}
     * 的核心路径实现：ATTACK_DAMAGE 属性 + 生物附魔加成 + {@code causeMobDamage}。</p>
     *
     * <p>平台取舍：{@code EntityMob} 版本还带击退附魔与 {@code applyEnchantments}；
     * 蝙蝠不持器械、无击退附魔来源，这两条在本端恒为空操作，按平台无实际效果记录。</p>
     */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        float damage = (float) this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue();
        if (target instanceof EntityLivingBase) {
            damage += net.minecraft.enchantment.EnchantmentHelper.getModifierForCreature(
                    this.getHeldItemMainhand(), ((EntityLivingBase) target).getCreatureAttribute());
        }
        return target.attackEntityFrom(net.minecraft.util.DamageSource.causeMobDamage(this), damage);
    }

    /** R196 两个子类的 {@code collideWithEntity} 共用同一段碰撞判定。 */
    @Override
    protected void collideWithEntity(Entity entity) {
        super.collideWithEntity(entity);
        if (this.attackCooldown > 0 || entity != this.getAttackTarget()) {
            return;
        }
        // R196：boundingBox.copy().scaleXZ(0.5)（XZ 各缩一半）
        double shrink = this.width * 0.25D;
        AxisAlignedBB half = this.getEntityBoundingBox().grow(-shrink, 0.0D, -shrink);
        if (half.intersects(entity.getEntityBoundingBox()) && entity instanceof EntityLivingBase) {
            EntityLivingBase prey = (EntityLivingBase) entity;
            float before = prey.getHealth();
            boolean hit = this.attackEntityAsMob(entity);
            if (hit) {
                float lost = before - prey.getHealth();
                if (lost > 0.0F) {
                    this.onPreyHit(prey, lost);
                }
            }
        }
        this.attackCooldown = 20;
    }

    /** 命中并造成掉血后的子类差异（吸血 / 视野变暗）。 */
    protected abstract void onPreyHit(EntityLivingBase target, float healthLost);

    @Override
    public int getMaxSpawnedInChunk() {
        return 8;
    }

    @Override
    protected ResourceLocation getLootTable() {
        return null;
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        this.attackCooldown = compound.getShort("icpm_attack_cooldown");
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setShort("icpm_attack_cooldown", (short) this.attackCooldown);
    }
}
