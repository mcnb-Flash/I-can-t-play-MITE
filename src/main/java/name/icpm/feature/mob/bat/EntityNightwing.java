package name.icpm.feature.mob.bat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.world.World;

import name.icpm.feature.mob.undead.ICPMUndeadDamage;

/**
 * R196 {@code EntityNightwing}（夜翼，{@code EntityNightwing.java:1-107}）的 1.12.2 移植。
 *
 * <p>公共的追击 / 碰撞 / 猎物检索在 {@link ICPMBatBase}；本类独有的部分：</p>
 * <ul>
 *   <li>{@code :26-29} attackDamage = 1×体型系数（基类）；</li>
 *   <li>{@code :31-34} 只受银 / 魔法 / 阳光伤害，其余全免；</li>
 *   <li>{@code :36-42} 阳光直射处不允许生成；</li>
 *   <li>{@code :44-52} 冷却递减 + 每 20 tick 找 32 格内猎物（基类）；</li>
 *   <li>{@code :54-67} 服务端：阳光下受 1000 点阳光伤害；否则每 40 tick 按
 *       {@code (0.4 − 亮度) × 10} 取整回血；</li>
 *   <li>{@code :69-72} 猎物 = 非创造玩家 / 真动物 / 村民；</li>
 *   <li>{@code :74-84} 命中玩家后增加视野变暗值、攻击冷却 20 tick；</li>
 *   <li>{@code :86-106} 每区块 8 只、UNDEAD、不怕火/岩浆。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：{@code vision_dimming} 的客户端渲染层（R196
 * {@code GuiIngame.renderVisionDim}）在 1.12.2 无对应管线；与既有 {@code EntityShadow}
 * 采用同一口径，本条列为客户端渲染阶段的待接线项，不在本轮编造近似药水效果。
 * {@code getBrightness(1.0f)} 本端用无参 {@code getBrightness()}。</p>
 */
public class EntityNightwing extends ICPMBatBase {

    public EntityNightwing(World world) {
        super(world);
    }

    /** R196 {@code isImmuneTo :31-34}：只有银 / 魔法 / 阳光三类能造成伤害。 */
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

    /** R196 {@code getCanSpawnHere :36-42}。 */
    @Override
    public boolean getCanSpawnHere() {
        if (ICPMUndeadDamage.isInSunlight(this.world, this.posX, this.posY, this.posZ)) {
            return false;
        }
        return super.getCanSpawnHere();
    }

    /** R196 {@code onLivingUpdate :54-67}。 */
    @Override
    public void onLivingUpdate() {
        if (!this.world.isRemote) {
            if (ICPMUndeadDamage.isInSunlight(this.world, this.posX, this.posY, this.posZ)) {
                this.attackEntityFrom(ICPMUndeadDamage.SUNLIGHT, 1000.0F);
            } else if (this.ticksExisted % 40 == 0) {
                int amountToHeal = (int) ((0.4F - this.getBrightness()) * 10.0F);
                if (amountToHeal > 0) {
                    this.heal((float) amountToHeal);
                }
            }
        }
        super.onLivingUpdate();
    }

    /** R196 {@code collideWithEntity :74-84}：命中玩家增加视野变暗（渲染层待接线）。 */
    @Override
    protected void onPreyHit(net.minecraft.entity.EntityLivingBase target, float healthLost) {
        if (target instanceof EntityPlayer) {
            name.icpm.feature.mob.ICPMVisionDimming.add((EntityPlayer) target,
                    name.icpm.feature.mob.undead.ICPMUndeadDamage
                            .getAmountAfterResistance(target, 1.25F, 4));
        }
    }

    @Override
    public EnumCreatureAttribute getCreatureAttribute() {
        return EnumCreatureAttribute.UNDEAD;
    }

    /** R196 {@code EntityBat.getExperienceValue :121-129}：夜翼 10。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return 10;
    }

    /** 供渲染器判定（R196 {@code EntityBat.isNightwing :368-370}）。 */
    public boolean isNightwing() {
        return true;
    }

    @Override
    protected boolean preysUpon(Entity target) {
        return super.preysUpon(target);
    }
}
