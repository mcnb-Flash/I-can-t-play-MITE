package name.icpm.feature.mob.beast;

import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

import name.icpm.feature.moon.ICPMMoonPhase;

/**
 * R196 {@code EntityDireWolf}（恐狼，{@code EntityDireWolf.java:1-72}）的 1.12.2 移植。
 *
 * <p>逐条对照：</p>
 * <ul>
 *   <li>{@code :17-20} 体型 0.6×0.8；maxHealth 驯服 24 / 野生 16，attackDamage 5；</li>
 *   <li>{@code :23-30} 低吼条件：非幼年、未驯、未发情、非蓝月夜，且 4 格内有玩家或 10% 概率；</li>
 *   <li>{@code :33-40} 音量 ×1.5、音调 ×0.8；</li>
 *   <li>{@code :43-51} 每 tick 0.004 概率锁定 4 格内玩家（同样五道排除条件）；</li>
 *   <li>{@code :54-64} 驯服骰：roll&lt;0.2 → −1，&lt;0.4 → 0，&gt;0.95 → 1，
 *       否则 {@code roll += rand * 玩家等级 * 0.02} 后 &lt;0.5 → −1、&lt;1.0 → 0、其余 → 1；</li>
 *   <li>{@code :67-70} 经验 ×2。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：1.12.2 没有 {@code getTamingOutcome} 钩子，本端覆写
 * {@code processInteract} 承载同一骰值逻辑；失败冷却 100 tick（R196 {@code EntityWolf.java:438}）
 * 用普通字段递减，未做 NBT 持久化。{@code getClosestVulnerablePlayer(4.0)} 本端以
 * {@code World.getClosestPlayer(..., false)} 加「非创造、非旁观」过滤表达。</p>
 */
public class EntityDireWolf extends EntityWolf {

    /** R196 {@code EntityWolf.taming_cooldown}：驯服失败后 100 tick 内不再尝试。 */
    private int tamingCooldown;

    public EntityDireWolf(World world) {
        super(world);
        this.setSize(0.6F, 0.8F);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(this.isTamed() ? 24.0D : 16.0D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
    }

    /** R196 {@code :23-30}。 */
    @Override
    protected SoundEvent getAmbientSound() {
        if (!this.isChild() && !this.isTamed() && !this.isInLove()
                && !ICPMMoonPhase.isBlueMoonNight(this.world)
                && (this.getVulnerablePlayerWithin4() != null || this.rand.nextFloat() < 0.1F)) {
            return SoundEvents.ENTITY_WOLF_GROWL;
        }
        return super.getAmbientSound();
    }

    @Override
    protected float getSoundVolume() {
        return super.getSoundVolume() * 1.5F;
    }

    @Override
    protected float getSoundPitch() {
        return super.getSoundPitch() * 0.8F;
    }

    /** R196 {@code onUpdate_}（{@code :43-51}）：0.004 概率主动锁定 4 格内玩家。 */
    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (this.tamingCooldown > 0) {
            --this.tamingCooldown;
        }
        if (!this.world.isRemote && !this.isChild() && !this.isTamed() && !this.isInLove()
                && !ICPMMoonPhase.isBlueMoonNight(this.world) && this.rand.nextFloat() < 0.004F) {
            EntityPlayer player = this.getVulnerablePlayerWithin4();
            if (player != null) {
                this.setAttackTarget(player);
            }
        }
    }

    /** R196 {@code getClosestVulnerablePlayer(4.0)}。 */
    private EntityPlayer getVulnerablePlayerWithin4() {
        EntityPlayer player = this.world.getClosestPlayer(this.posX, this.posY, this.posZ, 4.0D, false);
        if (player == null || player.isCreative() || player.isSpectator() || player.isDead) {
            return null;
        }
        return player;
    }

    /**
     * R196 {@code EntityWolf.onEntityRightClicked}（{@code :432-456}）+ 恐狼覆写的骰值。
     * 结果 ≤0 为失败（&lt;0 且非蓝月夜会惹怒并锁定玩家），&gt;0 为成功驯服。
     */
    @Override
    public boolean processInteract(EntityPlayer player, EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (this.isTamed() || held.isEmpty() || held.getItem() != Items.BONE || this.tamingCooldown > 0) {
            return super.processInteract(player, hand);
        }
        if (this.world.isRemote) {
            return true;
        }
        int outcome = rollTamingOutcome(player);
        if (outcome <= 0) {
            this.playTameEffect(false);
            this.world.setEntityState(this, (byte) 6);
            this.tamingCooldown = 100;
            if (outcome < 0 && !ICPMMoonPhase.isBlueMoonNight(this.world)) {
                this.setAttackTarget(player);
            }
        } else {
            this.setTamedBy(player);
            this.getNavigator().clearPath();
            this.setAttackTarget(null);
            this.setOwnerId(player.getUniqueID());
            this.playTameEffect(true);
            this.world.setEntityState(this, (byte) 7);
            this.playSound(this.rand.nextInt(2) == 0
                    ? SoundEvents.ENTITY_WOLF_AMBIENT : SoundEvents.ENTITY_WOLF_PANT, 1.0F, 1.0F);
        }
        if (!player.isCreative()) {
            held.shrink(1);
        }
        return true;
    }

    /** R196 {@code EntityDireWolf.getTamingOutcome}（{@code :54-64}）。 */
    private int rollTamingOutcome(EntityPlayer player) {
        float roll = this.rand.nextFloat();
        if (roll < 0.2F) {
            return -1;
        }
        if (roll < 0.4F) {
            return 0;
        }
        if (roll > 0.95F) {
            return 1;
        }
        roll += this.rand.nextFloat() * (float) player.experienceLevel * 0.02F;
        return roll < 0.5F ? -1 : (roll < 1.0F ? 0 : 1);
    }

    /** R196 {@code getExperienceValue()} × 2。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 2;
    }

    /** 打火石点燃规则用（R196 {@code ItemFlintAndSteel.java:69-75}）。 */
    public boolean isDireWolf() {
        return true;
    }

    /** 供打火石事件判断是否可点燃（仅已驯服个体）。 */
    public boolean canBeIgnitedByFlintAndSteel() {
        return this.isTamed();
    }

    /** R196 {@code setTarget(player)}。 */
    public void setHostileTarget(Entity target) {
        if (target instanceof net.minecraft.entity.EntityLivingBase) {
            this.setAttackTarget((net.minecraft.entity.EntityLivingBase) target);
        }
    }
}
