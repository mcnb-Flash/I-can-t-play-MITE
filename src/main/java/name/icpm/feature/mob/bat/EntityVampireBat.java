package name.icpm.feature.mob.bat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityOcelot;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

/**
 * R196 {@code EntityVampireBat}（吸血蝙蝠，{@code EntityVampireBat.java:1-99}）的 1.12.2 移植。
 *
 * <p>公共的追击 / 碰撞 / 猎物检索在 {@link ICPMBatBase}；本类只写吸血蝙蝠独有的部分：</p>
 * <ul>
 *   <li>{@code :21-40} {@code feed_cooldown} 的 NBT 读写；</li>
 *   <li>{@code :42-65} 每 tick 冷却递减、血量回落即解除饱食冷却、冷却期内只锁定玩家；
 *       每 20 tick 检索 32 格内最近猎物；</li>
 *   <li>{@code :68-73} 猎物判据：冷却期内只吃非创造玩家，否则玩家 / 真动物 / 村民；</li>
 *   <li>{@code :75-94} 碰撞命中后按掉血量回血、让豹猫反咬、满血后进入 1200 tick 饱食冷却
 *       （巨蝠除外），攻击冷却 20 tick；</li>
 *   <li>{@code :96-98} 每区块最多 8 只。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：R196 的 {@code heal(amount, EnumEntityFX.vampiric_gain)} 带专用粒子，
 * 1.12.2 无对应 {@code EnumEntityFX}，本端只保留 {@code heal(amount)} 数值，粒子按平台
 * 缺表达手段记录（不编造替代粒子）。</p>
 */
public class EntityVampireBat extends ICPMBatBase {

    /** R196 {@code feed_cooldown}：吃饱后 1200 tick 内不再猎食。 */
    private int feedCooldown;

    public EntityVampireBat(World world) {
        super(world);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        this.feedCooldown = compound.getShort("feed_cooldown");
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        if (this.feedCooldown > 0) {
            compound.setShort("feed_cooldown", (short) this.feedCooldown);
        }
    }

    /** R196 {@code onUpdate_ :42-65}（冷却逻辑必须排在基类的「找猎物」之前）。 */
    @Override
    public void onLivingUpdate() {
        if (this.feedCooldown > 0) {
            if (this.getHealth() < this.getMaxHealth()) {
                this.feedCooldown = 0;
            } else if (--this.feedCooldown > 0) {
                EntityLivingBase target = this.getAttackTarget();
                if (target != null && !this.preysUpon(target)) {
                    this.setAttackTarget(null);
                }
            }
        }
        super.onLivingUpdate();
    }

    /** R196 {@code preysUpon :68-73}。 */
    @Override
    protected boolean preysUpon(Entity target) {
        if (this.feedCooldown > 0) {
            return target instanceof EntityPlayer && !((EntityPlayer) target).isCreative();
        }
        return super.preysUpon(target);
    }

    /** R196 {@code collideWithEntity :75-94} 命中后的吸血后果。 */
    @Override
    protected void onPreyHit(EntityLivingBase target, float healthLost) {
        this.heal(healthLost);
        if (target instanceof EntityOcelot) {
            EntityOcelot ocelot = (EntityOcelot) target;
            if (ocelot.getHealth() > 0.0F && ocelot.getAttackTarget() == null) {
                ocelot.setAttackTarget(this);
            }
        }
        if (!(this instanceof EntityGiantVampireBat) && this.getHealth() >= this.getMaxHealth()) {
            this.feedCooldown = 1200;
        }
    }

    /** R196 {@code EntityBat.getExperienceValue :121-129}：吸血 5 / 巨蝠 10。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return this.isGiantSized() ? 10 : 5;
    }

    public boolean isVampireBat() {
        return true;
    }
}
