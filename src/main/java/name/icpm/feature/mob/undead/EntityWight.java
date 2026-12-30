package name.icpm.feature.mob.undead;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import name.icpm.ICPM;

/**
 * R196 {@code EntityWight}（尸妖，1.12.2 移植）。
 *
 * <p>数值取自 {@code EntityWight.java:47-53}：followRange 40 / movementSpeed 0.25 /
 * attackDamage 5；maxHealth 未覆写（默认 20）。</p>
 *
 * <p>忠实要点：</p>
 * <ul>
 *   <li><b>免疫</b>（{@code EntityWight.java:56-58}）：只有「带火 / 岩浆 / 银质 / 魔法」
 *       四种伤害能生效，其余（含摔落、窒息、普通刀剑、箭矢）全部无效——R196 是在
 *       {@code isImmuneTo} 里整条拦掉，连击退都没有；</li>
 *   <li><b>吸取经验</b>（{@code :70-79}）：命中玩家且掉血时 40% 概率扣除经验，
 *       {@code drain = max((level+1)*10, 20)}，再按银甲覆盖率折减
 *       （{@code getDrainAfterResistance = drain * (1 - silverCoverage*0.5)}）；</li>
 *   <li><b>掉落</b>（{@code :99-118}）：腐肉 50%（玩家击杀）/25%，稀有掉落概率
 *       {@code nextInt(200) < 5 + looting*2} → 铜/银/金/铁粒各 1/4；</li>
 *   <li>生物属性 UNDEAD；经验 ×2（5 → 10）。</li>
 * </ul>
 *
 * <p>平台取舍：1.12.2 的 {@link DamageSource} 没有 aspect 标记，判据改由
 * {@link ICPMUndeadDamage} 现场计算（手持银质武器 / 攻击者手持附魔 / 魔法伤害源）。
 * R196 的「银质箭矢」需要箭矢带材质，1.12.2 无此字段且本端尚未实现银箭，按不存在处理。</p>
 */
public class EntityWight extends EntityMob {

    public EntityWight(World world) {
        super(world);
        if (this.getNavigator() instanceof net.minecraft.pathfinding.PathNavigateGround) {
            ((net.minecraft.pathfinding.PathNavigateGround) this.getNavigator()).setBreakDoors(true);
        }
        // R196 tasks：0 游泳 / 2 近战 / 4 靠近据点 / 6 游荡 / 7 看玩家 / 7 呆立
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, false));
        this.tasks.addTask(4, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D));
        this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        this.tasks.addTask(7, new EntityAILookIdle(this));
        // R196 targetTasks：1 反击 / 2 玩家
        this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, true));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
    }

    /**
     * R196 {@code isImmuneTo}：{@code !fire && !lava && !silver && !magic} 即免疫。
     * 1.12.2 无 {@code isImmuneTo}，等价覆写在伤害入口——返回 false 与 R196 返回 null 同效
     * （不扣血、不击退、不进无敌帧）。
     */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (!acceptsDamageFrom(source)) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    private boolean acceptsDamageFrom(DamageSource source) {
        if (source == null) {
            return true;
        }
        // 1.12.2 的 LAVA 自身 fireDamage = true，故 isFireDamage() 已覆盖「火 + 岩浆」两路
        if (source.isFireDamage()) {
            return true;
        }
        if (ICPMUndeadDamage.hasSilverAspect(source)) {
            return true;
        }
        return ICPMUndeadDamage.hasMagicAspect(source);
    }

    /** R196 {@code attackEntityAsMob}：掉血后 40% 概率吸取玩家经验。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && target instanceof EntityPlayer && this.rand.nextFloat() < 0.4F) {
            EntityPlayer player = (EntityPlayer) target;
            int drain = Math.max((player.experienceLevel + 1) * 10, 20);
            float resistance = ICPMUndeadDamage.getResistanceToDrain(player);
            int actual = Math.round(drain * (1.0F - resistance));
            player.addExperience(-actual);
        }
        return hit;
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
        // R196：腐肉 50%（玩家击杀）/ 25%
        float chance = wasRecentlyHit ? 0.5F : 0.25F;
        if (this.rand.nextFloat() < chance) {
            this.dropItem(Items.ROTTEN_FLESH, 1);
        }
        // R196：稀有掉落 nextInt(getBaseChanceOfRareDrop()=200) < 5 + looting*2
        if (wasRecentlyHit && this.rand.nextInt(200) < 5 + lootingModifier * 2) {
            switch (this.rand.nextInt(4)) {
                case 0:
                    dropOptional("copper_nugget");
                    break;
                case 1:
                    dropOptional("silver_nugget");
                    break;
                case 2:
                    this.dropItem(Items.GOLD_NUGGET, 1);
                    break;
                default:
                    this.dropItem(Items.IRON_NUGGET, 1);
                    break;
            }
        }
    }

    private void dropOptional(String regName) {
        Item item = Item.REGISTRY.getObject(new ResourceLocation(ICPM.MOD_ID, regName));
        if (item != null) {
            this.dropItem(item, 1);
        }
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() {
        return EnumCreatureAttribute.UNDEAD;
    }

    /** R196 {@code getExperienceValue()} = 基值 5 × 2。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return 10;
    }

    /** R196 {@code playStepSound}：mob.zombie.step，音量 0.15。 */
    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.block.Block blockIn) {
        this.playSound(SoundEvents.ENTITY_ZOMBIE_STEP, 0.15F, 1.0F);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ICPMUndeadSounds.WIGHT_SAY;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ICPMUndeadSounds.WIGHT_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ICPMUndeadSounds.WIGHT_DEATH;
    }

    /** 仅地表维度（0）自然生成，避免污染地下世界。 */
    @Override
    public boolean getCanSpawnHere() {
        return super.getCanSpawnHere() && this.world.provider.getDimension() == 0;
    }
}
