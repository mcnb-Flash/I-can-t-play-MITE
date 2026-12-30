package name.icpm.feature.mob.undead;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBreakDoor;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.init.SoundEvents;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 {@code EntityGhoul}（食尸鬼，1.12.2 移植）。
 *
 * <p>R196：{@code extends EntityAnimalWatcher extends EntityMob}。数值取自
 * {@code EntityGhoul.java:57-63}：followRange 40 / movementSpeed 0.28 / attackDamage 5，
 * maxHealth 未覆写（沿用默认 20）。</p>
 *
 * <p>忠实要点：</p>
 * <ul>
 *   <li>攻击命中后给目标缓慢（{@code EntityGhoul.java:70-82}：{@code moveSlowdown} 50 tick,
 *       amplifier 5）；</li>
 *   <li>猎食动物（{@code preysUpon} = {@code EntityAnimal}）、攻击村民；</li>
 *   <li>可破门（{@code getNavigator().setBreakDoors(true)} + {@code EntityAIBreakDoor}）；</li>
 *   <li>无掉落（{@code getDropItemId} 返回 -1）；</li>
 *   <li>生物属性 {@code EnumCreatureAttribute.UNDEFINED}（不吃亡灵杀手附魔）；</li>
 *   <li>经验 ×2（R196 基值 5 → 10）。</li>
 * </ul>
 *
 * <p>平台取舍：R196 的 {@code EntityAnimalWatcher} 会主动挖开挡路方块
 * （{@code destroy_block_x/progress/cooloff}），1.12.2 没有等价的「挖方块 AI」，
 * 本端用 {@code EntityAIBreakDoor}（破门）表达同一意图；挖掘方块分支按平台不支持处理。</p>
 */
public class EntityGhoul extends EntityMob {

    public EntityGhoul(World world) {
        super(world);
        // R196 getNavigator().setBreakDoors(true)
        if (this.getNavigator() instanceof net.minecraft.pathfinding.PathNavigateGround) {
            ((net.minecraft.pathfinding.PathNavigateGround) this.getNavigator()).setBreakDoors(true);
        }
        // R196 tasks：0 游泳 / 1 破门 / 2 近战 / 4 靠近据点 / 6 游荡 0.8 / 7 看玩家 / 7 呆立
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new EntityAIBreakDoor(this));
        this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, false));
        this.tasks.addTask(4, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 0.8D));
        this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        this.tasks.addTask(7, new EntityAILookIdle(this));
        // R196 targetTasks：1 反击 / 2 玩家 / 2 村民 / 3 动物
        this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, true));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityVillager.class, false));
        this.targetTasks.addTask(3, new EntityAINearestAttackableTarget(this, EntityAnimal.class, true));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.28D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
    }

    /** R196 {@code attackEntityAsMob}：掉血后追加缓慢（50 tick, amplifier 5）。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && target instanceof EntityLivingBase) {
            ((EntityLivingBase) target).addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, 50, 5));
        }
        return hit;
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() {
        return EnumCreatureAttribute.UNDEFINED;
    }

    /** R196 {@code getExperienceValue()} = 基值 5 × 2。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return 10;
    }

    /** R196 无掉落（{@code getDropItemId} = -1）。 */
    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
    }

    /** R196 {@code playStepSound}：mob.zombie.step，音量 0.15。 */
    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block blockIn) {
        this.playSound(SoundEvents.ENTITY_ZOMBIE_STEP, 0.15F, 1.0F);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ICPMUndeadSounds.GHOUL_SAY;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ICPMUndeadSounds.GHOUL_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ICPMUndeadSounds.GHOUL_DEATH;
    }

    /** 仅地表维度（0）自然生成，避免污染地下世界。 */
    @Override
    public boolean getCanSpawnHere() {
        return super.getCanSpawnHere() && this.world.provider.getDimension() == 0;
    }
}
