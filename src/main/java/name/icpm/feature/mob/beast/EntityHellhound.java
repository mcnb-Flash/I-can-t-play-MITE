package name.icpm.feature.mob.beast;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILeapAtTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

import name.icpm.feature.livestock.ai.ICPMAIGetOutOfWater;
import name.icpm.feature.mob.ICPMMobSounds;

/**
 * R196 {@code EntityHellhound}（地狱犬，{@code EntityHellhound.java:1-157}）的 1.12.2 移植。
 *
 * <p>R196：{@code extends EntityWolf implements IMob}。构造里清空原版 AI 表后按
 * {@code :32-46} 重装：1 游泳 / 2 扑击 0.4 / 3 近战 1.0 / 4 出水 / 4 出岩浆 /
 * 6 游荡 1.0 / 7 看玩家 8 格 / 7 呆立；目标表 1 反击 / 2 玩家 / 4 动物(20)。</p>
 *
 * <p>数值（{@code :49-55}）：movementSpeed 0.4 / maxHealth 20 / attackDamage 4。</p>
 *
 * <p>其他逐条：{@code :66-84} 四种音效；{@code :86-88} 无掉落；
 * {@code :90-100} 命中后 40% 喷火（1~8 秒）；{@code :102-116} 不可交互、不可驯服、
 * 不可繁殖、不算生物学生命体；{@code :114-120} 白天露天寻路权重 −0.5，否则 10.0；
 * {@code :126-136} 按 {@code EntityMob.isValidLightLevel} 的黑暗门槛生成、不怕火/岩浆；
 * {@code :138-145} 经验 ×3、不可在浅水生成。</p>
 *
 * <p><b>平台取舍（逐条记录，未跳过行为）</b>：</p>
 * <ul>
 *   <li>R196 的 {@code setAvoidsWater(true)} 在 1.12.2 对应 {@link PathNavigateGround#setCanSwim(boolean)}
 *       的<b>反义</b>，故本端写 {@code setCanSwim(false)}。</li>
 *   <li>R196 的 {@code EntityAIGetOutOfLava} 本端没有对应 AI（ICPM 只移植了出水 AI），
 *       该条按平台缺表达手段记录；出水走 {@link ICPMAIGetOutOfWater}。</li>
 *   <li>{@code isHarmedByFire/Lava} 在 1.12.2 无对应方法，改由 {@code attackEntityFrom}
 *       拦截一切 {@link DamageSource#isFireDamage()} 并每 tick {@code extinguish()} 表达。</li>
 *   <li>{@code isHostileToPlayers()} / {@code isEntityBiologicallyAlive()} / {@code isFoodItem()} /
 *       {@code canSpawnInShallowWater()} 在 1.12.2 无同名字段：分别由 {@code IMob}、
 *       {@code isBreedingItem=false} 及 {@code containsAnyLiquid} 检查承载。</li>
 *   <li>{@code getLongDistanceLivingSound()} 返回 null：1.12.2 无长距音效钩子，不注册。</li>
 * </ul>
 */
public class EntityHellhound extends EntityWolf implements IMob {

    public EntityHellhound(World world) {
        super(world);
        this.setSize(0.6F, 0.8F);
        // R196 setAvoidsWater(true) == 1.12.2 setCanSwim(false)
        if (this.getNavigator() instanceof PathNavigateGround) {
            ((PathNavigateGround) this.getNavigator()).setCanSwim(false);
        }
        // R196 :32-46：清空原版狼的 AI 表后重装
        this.tasks.taskEntries.clear();
        this.targetTasks.taskEntries.clear();
        this.tasks.addTask(1, new EntityAISwimming(this));
        this.tasks.addTask(2, new EntityAILeapAtTarget(this, 0.4F));
        this.tasks.addTask(3, new EntityAIAttackMelee(this, 1.0D, true));
        this.tasks.addTask(4, new ICPMAIGetOutOfWater(this, 1.0F));
        this.tasks.addTask(6, new EntityAIWanderAvoidWater(this, 1.0D));
        this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        this.tasks.addTask(7, new EntityAILookIdle(this));
        this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, true));
        this.targetTasks.addTask(4, new EntityAINearestAttackableTarget(this, EntityAnimal.class, 20,
                true, false, com.google.common.base.Predicates.<EntityAnimal>alwaysTrue()));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.4D);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4.0D);
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ICPMMobSounds.HELLHOUND_SAY;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ICPMMobSounds.HELLHOUND_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ICPMMobSounds.HELLHOUND_DEATH;
    }

    /** R196 {@code :90-100}：命中且目标未被摧毁时 40% 喷火 1~8 秒。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && !target.isDead && this.getRNG().nextFloat() < 0.4F) {
            this.playSound(ICPMMobSounds.HELLHOUND_BREATH, 4.0F, 1.0F);
            target.setFire(1 + this.rand.nextInt(8));
        }
        return hit;
    }

    /** R196 {@code isHarmedByFire/Lava} = false。 */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source != null && source.isFireDamage()) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void onLivingUpdate() {
        if (this.isBurning()) {
            this.extinguish();
        }
        super.onLivingUpdate();
    }

    /** R196 {@code :86-88} 无掉落。 */
    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
    }

    /** R196 无掉落表（原版狼的 loot table 不能挂到地狱犬上）。 */
    @Override
    protected ResourceLocation getLootTable() {
        return null;
    }

    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        return false;
    }

    @Override
    public boolean canMateWith(EntityAnimal other) {
        return false;
    }

    @Override
    public boolean isBreedingItem(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isTamed() {
        return false;
    }

    /**
     * R196 {@code :114-120}：{@code if (worldObj.isDaytime() && canBlockSeeTheSky(x,y,z)) return -0.5f; return 10.0f;}
     *
     * <p><b>2026-11-06 复核纠正</b>：此前误写成「非白天且露天」，方向反了。R196 的语义是
     * 地狱犬白天在露天找路时权重极低（躲太阳），夜里/地下才是 10.0。
     * R196 {@code World.isDaytime()}（{@code World.java:1526-1529}）读的是
     * {@code getAdjustedTimeOfDay(getTimeOfDay())}，即<b>当日</b>时间而非总世界时间；
     * 1.12.2 对应 {@code world.getWorldTime()}，{@code ICPMMoonPhase.isDaytime(long)} 已按
     * R196 的 5000~19000 白昼口径实现，故此处直接取反是错的，必须不带 {@code !}。</p>
     */
    @Override
    public float getBlockPathWeight(BlockPos pos) {
        if (name.icpm.feature.moon.ICPMMoonPhase.isDaytime(this.world.getWorldTime())
                && this.world.canSeeSky(pos)) {
            return -0.5F;
        }
        return 10.0F;
    }

    /**
     * R196 {@code isValidLightLevel()} 借用的是 {@code EntityMob.isValidLightLevel(this)}，
     * 本端逐句复刻 1.12.2 {@code EntityMob.isValidLightLevel} 的黑暗门槛，
     * 并叠加 {@code EntityLiving.getCanSpawnHere} 的碰撞/液体检查。
     */
    @Override
    public boolean getCanSpawnHere() {
        BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
        if (this.world.getLightFor(EnumSkyBlock.SKY, pos) > this.rand.nextInt(32)) {
            return false;
        }
        int light = this.world.getLightFromNeighbors(pos);
        if (this.world.isThundering()) {
            int subtracted = this.world.getSkylightSubtracted();
            this.world.setSkylightSubtracted(10);
            light = this.world.getLightFromNeighbors(pos);
            this.world.setSkylightSubtracted(subtracted);
        }
        return light <= this.rand.nextInt(8)
                && this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty()
                && !this.world.containsAnyLiquid(this.getEntityBoundingBox());
    }

    /** R196 {@code getExperienceValue()} × 3。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 3;
    }

    /** 供打火石点燃规则使用（R196 {@code ItemFlintAndSteel.java:64-66}）。 */
    public boolean isHellhound() {
        return true;
    }

    /** 攻击目标（供打火石事件设置，等价于 R196 的 {@code setTarget}）。 */
    public void setHostileTarget(EntityLivingBase target) {
        this.setAttackTarget(target);
    }
}
