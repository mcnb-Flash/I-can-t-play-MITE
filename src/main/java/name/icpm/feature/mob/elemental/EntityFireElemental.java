package name.icpm.feature.mob.elemental;

import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

import name.icpm.feature.heal.ICPMBiologicallyAlive;
import name.icpm.feature.livestock.ai.ICPMAIGetOutOfWater;
import name.icpm.feature.livestock.ai.ICPMAISeekShelterFromRain;

/**
 * R196 {@code EntityFireElemental}（{@code EntityFireElemental.java:1-212}）的 1.12.2 移植。
 *
 * <p><b>它没有生成表</b>——{@code BiomeGenBase} 里翻不到它。唯一的出生方式是
 * <b>流动岩浆方块的随机 tick</b>（{@code BlockStationary.java:43-66}）：
 * 下界岩浆表面 1/4 概率、或岩浆上方两格空气；且 16 格内已有 2 只就不再生成。
 * 所以「刷新概率小」不能成为不做的理由，这正是它唯一的入口。
 *
 * <p>本体是一团<b>看不见的火</b>：{@code RenderFireElemental.getModelOpacity = 0}，
 * 贴图 {@code textures/entity/fire_elemental.png} 实测 2048 像素 alpha 全 0，
 * 也没有 {@code _glow} 兄弟文件。玩家看到的只有 {@code isBurning() = true} 带出的火焰层
 * 与蒸汽粒子。
 *
 * <p>核心数值（全部出自源码）：
 * <ul>
 *   <li>{@code :53-61} 属性：followRange 40 / speed 0.25 / attackDamage 5.0，血量走默认 20；</li>
 *   <li>{@code :83} 水里每 40 tick 挨 1 点水伤害；</li>
 *   <li>{@code :85-97} 湿身 → 每 2~8 tick 嘶一声，{@code inWater ? 1 : 4} 分之一概率再挨 1 点；
 *       不湿 → 每 30~50 tick 响火焰声，泡在岩浆里则回 4 点血；</li>
 *   <li>{@code :117-124} 命中目标后点燃 6 秒；</li>
 *   <li>{@code :166-171} 不回血、不是生物（{@code ICPMBiologicallyAlive}）；</li>
 *   <li>{@code :196-199} 经验 = 默认 5 × 3 = 15。</li>
 * </ul>
 *
 * <p>三处「不在本类里」的 R196 特判也一并记在这里，实现分散在别处：
 * {@code EntityLivingBase:319}（死亡动画直接跳到 20 tick，见 {@link #onDeathUpdate()}）、
 * {@code EntityLivingBase:1573}（岩浆里移动系数 0.1，见 {@code ICPMLavaSwimMixin}）、
 * {@code EntityLiving:1581}（受击必反击，见 {@code ICPMBackDamageMixin}）、
 * {@code EntitySnowball:43}`（雪球打它 3 点 + 淬火，见 {@code ICPMSnowballMixin}）、
 * {@code Entity:518}（每 tick 5% 概率点燃周围，见 {@code ICPMIgniteSurroundingsMixin}）。
 */
public class EntityFireElemental extends EntityMob implements ICPMBiologicallyAlive {

    private int ticksUntilNextFireSound;
    private int ticksUntilNextFizzSound;

    public EntityFireElemental(World world) {
        super(world);
        this.setSize(0.6F, 1.8F);
        // R196 :164-166 isHarmedByFire/isHarmedByLava = false；1.12.2 的 isImmuneToFire() 是 final
        this.isImmuneToFire = true;
        // R196 :44 getNavigator().setAvoidsWater(true)；1.12.2 是反义的 setCanSwim(false)
        if (this.getNavigator() instanceof PathNavigateGround) {
            ((PathNavigateGround) this.getNavigator()).setCanSwim(false);
        }
        // R196 :45-56：先清空 EntityMob 默认 AI，再逐条装回（注意优先级 2 上挂了三条）
        this.tasks.taskEntries.clear();
        this.targetTasks.taskEntries.clear();
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new ICPMAIGetOutOfWater(this, 1.0F));
        // R196 :46 «近战玩家 1.0»，1.12.2 的 EntityAIAttackMelee 不绑目标类
        this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, false));
        // R196 :48 EntityAISeekShelterFromRain(this, 1.0f, true)
        this.tasks.addTask(2, new ICPMAISeekShelterFromRain(this, 1.0F, true));
        // R196 :47 «近战村民 1.0 longMemory»
        this.tasks.addTask(3, new EntityAIAttackMelee(this, 1.0D, true));
        this.tasks.addTask(4, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(6, new EntityAIWander(this, 1.0D));
        this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityPlayer>(this, EntityPlayer.class, true));
        // R196 里村民目标由 EntityAIAttackOnCollide(villager, 1.0, true) 自带，1.12.2 须显式登记
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget<EntityVillager>(this, EntityVillager.class, false));
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        // R196 :55-58；血量不设，走 SharedMonsterAttributes 默认 20
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.25D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
    }

    // ------------------------------------------------------------------ 伤害免疫

    /**
     * R196 {@code :59-70 isImmuneTo}：
     * <pre>
     * if (isWater() || immediateEntity instanceof EntitySnowball) return false;
     * return !hasMagicAspect() || !(箭 ? launcher 有 flame 附魔 : 手上武器有 fireAspect 附魔);
     * </pre>
     * 直译为：<b>水与雪球永远打得中</b>；其余来源只有「魔法 + 火」双属性才破防。
     *
     * <p>1.12.2 映射：{@code isWater()} → {@code DamageSource.DROWN}；
     * {@code hasMagicAspect()} → {@code isMagicDamage()}（magic / indirectMagic / thorns 三类，
     * 与 R196 设置 magic aspect 的三处一一对应）；{@code hasFireAspect()} →
     * 燃烧中的箭（flame 的表现）或武器带火焰附加附魔。
     */
    private boolean isImmuneTo(DamageSource source) {
        if (source == null) {
            return false;
        }
        if (source == DamageSource.DROWN
                || source.getImmediateSource() instanceof net.minecraft.entity.projectile.EntitySnowball) {
            return false;
        }
        boolean fireAspect = false;
        if (source.getImmediateSource() instanceof net.minecraft.entity.projectile.EntityArrow) {
            fireAspect = source.getImmediateSource().isBurning();
        } else if (source.getTrueSource() instanceof net.minecraft.entity.EntityLivingBase) {
            net.minecraft.item.ItemStack held = ((net.minecraft.entity.EntityLivingBase) source.getTrueSource())
                    .getHeldItemMainhand();
            fireAspect = !held.isEmpty() && net.minecraft.enchantment.EnchantmentHelper
                    .getEnchantmentLevel(net.minecraft.init.Enchantments.FIRE_ASPECT, held) > 0;
        }
        return !source.isMagicDamage() || !fireAspect;
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (this.isImmuneTo(source)) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    // ------------------------------------------------------------------ 每 tick

    /** R196 {@code :76-102 onLivingUpdate}，逐句对应。 */
    @Override
    public void onLivingUpdate() {
        if (this.world.isRemote && this.isWet()) {
            this.spawnSteamParticles(this.isInWater() ? 10 : 1);
        }
        if (!this.world.isRemote) {
            if (name.icpm.feature.heal.ICPMNaturalHealing.ticksExistedWithOffset(this) % 40 == 0) {
                this.attackEntityFrom(DamageSource.DROWN, 1.0F);
            }
            if (this.isWet()) {
                if (--this.ticksUntilNextFizzSound <= 0) {
                    this.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.7F,
                            1.6F + (this.rand.nextFloat() - this.rand.nextFloat()) * 0.4F);
                    this.ticksUntilNextFizzSound = this.rand.nextInt(7) + 2;
                    if (this.rand.nextInt(this.isInWater() ? 1 : 4) == 0) {
                        this.attackEntityFrom(DamageSource.DROWN, 1.0F);
                    }
                }
            } else if (--this.ticksUntilNextFireSound <= 0) {
                this.playSound(SoundEvents.BLOCK_FIRE_AMBIENT,
                        1.0F + this.rand.nextFloat(), this.rand.nextFloat() * 0.7F + 0.3F);
                this.ticksUntilNextFireSound = this.rand.nextInt(21) + 30;
                if (this.isInLava()) {
                    this.heal(4.0F);
                }
            }
        }
        super.onLivingUpdate();
    }

    /**
     * R196 {@code Entity.spawnSteamParticles(int)}（{@code Entity.java:625-660}）：
     * 每个粒子随机落在包围盒内，带一点向上初速。
     */
    private void spawnSteamParticles(int count) {
        for (int i = 0; i < count; ++i) {
            this.world.spawnParticle(EnumParticleTypes.CLOUD,
                    this.posX + (this.rand.nextDouble() - 0.5D) * (double) this.width,
                    this.posY + this.rand.nextDouble() * (double) this.height,
                    this.posZ + (this.rand.nextDouble() - 0.5D) * (double) this.width,
                    0.0D, 0.0D, 0.0D);
        }
    }

    // ------------------------------------------------------------------ 攻击 / 死亡

    /** R196 {@code :117-124}：命中且确实掉了血 → 点燃 6 秒。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit) {
            target.setFire(6);
        }
        return hit;
    }

    /**
     * R196 {@code EntityLivingBase.java:316-321}：死亡动画直接跳到 20 tick（即当 tick 结算掉落与经验）。
     * 1.12.2 的 {@code onDeathUpdate} 首句是 {@code ++deathTime}，故这里先压到 19。
     */
    @Override
    protected void onDeathUpdate() {
        if (this.deathTime < 19) {
            this.deathTime = 19;
        }
        super.onDeathUpdate();
    }

    // ------------------------------------------------------------------ 声音（R196 全静音）

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return null;
    }

    @Override
    protected void playStepSound(net.minecraft.util.math.BlockPos pos, net.minecraft.block.Block block) {
        // R196 :128-130 playStepSound 空实现
    }

    // ------------------------------------------------------------------ 免疫 / 生成

    /** R196 {@code :154-156}：始终处于着火状态（这也是玩家唯一能看见它的方式）。 */
    @Override
    public boolean isBurning() {
        return true;
    }

    /** R196 {@code :174-176 isValidLightLevel = true}：任何光照都能生成。 */
    @Override
    protected boolean isValidLightLevel() {
        return true;
    }

    /** R196 {@code :180-182}：默认经验的 3 倍（5 × 3 = 15）。 */
    @Override
    protected int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 3;
    }

    /** R196 {@code :184-186 canSpawnInShallowWater = false}。 */
    @Override
    public boolean getCanSpawnHere() {
        return super.getCanSpawnHere() && !this.world.containsAnyLiquid(this.getEntityBoundingBox());
    }

    // ------------------------------------------------------------------ 生物活性

    /** R196 {@code :166-169}：不回血（水/雪球打掉的血永远补不回来）。 */
    @Override
    public boolean healsWithTime() {
        return false;
    }

    /** R196 {@code :171-174}：不是生物 —— 回血不出心形粒子，再生/中毒/凋零无效。 */
    @Override
    public boolean isBiologicallyAlive() {
        return false;
    }

    @Override
    public boolean isPotionApplicable(net.minecraft.potion.PotionEffect effect) {
        if (effect != null) {
            net.minecraft.potion.Potion potion = effect.getPotion();
            if (potion == net.minecraft.init.MobEffects.REGENERATION
                    || potion == net.minecraft.init.MobEffects.POISON
                    || potion == net.minecraft.init.MobEffects.WITHER) {
                return false;
            }
        }
        return super.isPotionApplicable(effect);
    }
}
