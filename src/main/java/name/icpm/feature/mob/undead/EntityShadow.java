package name.icpm.feature.mob.undead;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIFleeSun;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAIRestrictSun;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWanderAvoidWater;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * R196 {@code EntityShadow}（暗影，1.12.2 移植）。
 *
 * <p>数值取自 {@code EntityShadow.java:47-53}：followRange 40 / movementSpeed 0.23 /
 * attackDamage 5；maxHealth 未覆写（默认 20）。</p>
 *
 * <p>忠实要点：</p>
 * <ul>
 *   <li><b>免疫</b>（{@code :56-58}）：只有「银质 / 魔法 / 阳光」能生效，普通刀剑、箭矢、
 *       摔落、火焰全部无效；</li>
 *   <li><b>阳光</b>（{@code :62-70}）：站在阳光直射处每 tick 受 1000 点（必死）；
 *       否则每 40 tick 按暗度回血 {@code (int)((0.4 - brightness) * 10)}；</li>
 *   <li><b>掐灭光源</b>（{@code :80} → {@code EntityLiving.java:1298}）；</li>
 *   <li><b>攻击</b>（{@code :85-98}）：命中后给目标虚弱 600 tick，并让玩家视野变暗
 *       （{@code vision_dimming += getAmountAfterResistance(2.0, 4)}）；</li>
 *   <li>不怕火/岩浆（{@code isHarmedByFire/Lava} 均为 false）；无掉落；UNDEAD；经验 10。</li>
 * </ul>
 *
 * <p>平台取舍：{@code vision_dimming} 的客户端屏幕变暗渲染层（R196
 * {@code GuiIngame.renderVisionDim}）在 1.12.2 无对应管线；数值层（累加 / 每 tick
 * 衰减 0.01 / 上限 2.0 / NBT 持久化）已由 {@code ICPMVisionDimming} 落地，
 * 视觉层列为客户端阶段的待接线项。伤害折减
 * {@code getAmountAfterResistance(2.0, 4)} 走的是 {@code getResistanceToShadow()}
 * （= 银甲覆盖率 × 0.5），本端由 {@link ICPMUndeadDamage#getSilverArmorCoverage} 提供数值基础。</p>
 */
public class EntityShadow extends EntityMob {

    public EntityShadow(World world) {
        super(world);
        // R196 tasks：0 游泳 / 2 限制日照 / 3 躲太阳 / 2 近战 / 4 靠近据点 / 6 游荡 / 7 看 / 7 呆立
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(2, new EntityAIRestrictSun(this));
        this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, false));
        this.tasks.addTask(3, new EntityAIFleeSun(this, 1.0D));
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
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.23D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
    }

    /**
     * R196 {@code isImmuneTo}：{@code !silver && !magic && !sunlight} 即免疫。
     * 阳光伤害走 {@link ICPMUndeadDamage#SUNLIGHT} 专用伤害源，在这里放行。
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
        if (source == ICPMUndeadDamage.SUNLIGHT) {
            return true;
        }
        if (ICPMUndeadDamage.hasSilverAspect(source)) {
            return true;
        }
        return ICPMUndeadDamage.hasMagicAspect(source);
    }

    /** R196 {@code isHarmedByFire() / isHarmedByLava()} 均为 false：不着火。 */
    @Override
    public void setFire(int seconds) {
        // R196 暗影不受火焰影响，故不让它进入着火状态
    }

    @Override
    public void onLivingUpdate() {
        if (!this.world.isRemote) {
            if (ICPMUndeadDamage.isInSunlight(this.world, this.posX, this.posY, this.posZ)) {
                // R196：阳光直射，1000 点阳光伤害（无视护甲）
                this.attackEntityFrom(ICPMUndeadDamage.SUNLIGHT, 1000.0F);
            } else if (this.ticksExisted % 40 == 0) {
                int amountToHeal = (int) ((0.4F - this.getBrightness()) * 10.0F);
                if (amountToHeal > 0) {
                    this.heal((float) amountToHeal);
                }
            }
        }
        ICPMLightSourceDisabler.tryDisable(this, this.recentlyHit != 0);
        super.onLivingUpdate();
    }

    /** R196 {@code attackEntityAsMob}：命中后给目标虚弱 600 tick（amplifier 0）。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        boolean hit = super.attackEntityAsMob(target);
        if (hit && target instanceof EntityLivingBase) {
            ((EntityLivingBase) target).addPotionEffect(new PotionEffect(MobEffects.WEAKNESS, 600, 0));
            // R196 EntityShadow.java:91：vision_dimming += getAmountAfterResistance(2.0, 4)
            if (target instanceof net.minecraft.entity.player.EntityPlayer) {
                net.minecraft.entity.player.EntityPlayer player = (net.minecraft.entity.player.EntityPlayer) target;
                name.icpm.feature.mob.ICPMVisionDimming.add(player,
                        ICPMUndeadDamage.getAmountAfterResistance(player, 2.0F, 4));
            }
        }
        return hit;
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

    /** R196 无掉落（{@code getDropItemId} = -1）。 */
    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
    }

    /** R196 {@code playStepSound} 空实现（暗影无脚步声）。 */
    @Override
    protected void playStepSound(net.minecraft.util.math.BlockPos pos, net.minecraft.block.Block blockIn) {
    }

    /** R196 {@code getSoundVolume} = 0.2。1.12.2 无按音效名改音量的钩子，统一在播放处压低。 */
    @Override
    protected float getSoundVolume() {
        return 0.2F;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ICPMUndeadSounds.SHADOW_SAY;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return ICPMUndeadSounds.SHADOW_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return ICPMUndeadSounds.SHADOW_DEATH;
    }

    /** 仅地表维度（0）自然生成，避免污染地下世界。 */
    @Override
    public boolean getCanSpawnHere() {
        return super.getCanSpawnHere() && this.world.provider.getDimension() == 0;
    }
}
