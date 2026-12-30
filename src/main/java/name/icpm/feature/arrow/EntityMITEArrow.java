package name.icpm.feature.arrow;

import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityEnderman;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketChangeGameState;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import name.icpm.feature.cubic.EntityGelatinousCube;
import name.icpm.feature.enchantment.ICPMEnchantments;

/**
 * R196 {@code EntityArrow.java} 伤害体系在 1.12.2 的承载实体。
 *
 * <p>命中伤害不沿用 1.12.2 原版的 {@code ceil(speed * damage) + 暴击随机整数}，
 * 而是逐条照搬 R196 {@code EntityArrow.java:346-455} 的浮点公式：
 * <ul>
 *   <li>{@code :351-362} {@code damage = speed * item_arrow.getDamage() * damage_multiplier}；
 *       亡灵 + 银箭 {@code ×1.25}（:355-357）、骷髅 {@code ×0.25}（:358-360）；</li>
 *   <li>{@code :363-377} 骷髅射出的箭有下限 {@code item_arrow.getDamage()*2 + 2}，
 *       长死者 {@code +2}、长死者守卫 {@code +3}，且非附魔弓直接取该下限；
 *       发射器射出的箭同样有该下限；</li>
 *   <li>{@code :378-380} 暴击 {@code ×(1.5 + rand.nextFloat()*0.5)}；</li>
 *   <li>{@code :383-397} 燃烧命中：非末影人点火 5 秒；命中胶质方块按速度分支淬火/追加 1 点伤害；</li>
 *   <li>{@code :398-406} 酸性胶质方块销毁怕酸箭（全部箭杆为木材，均怕酸）；骷髅互射销毁箭；</li>
 *   <li>{@code :409-455} 命中副作用：箭数 +1、击退、荆棘/节肢附魔、{@code random.bowhit} 音效、销毁箭。</li>
 * </ul>
 *
 * <p>发射构造 {@code :142-175} 与 {@code setThrowableHeading :191-213} 的秘银弓 ×1.25、
 * 古金属弓 ×1.1 速度加成也逐条保留。R196 的 {@code EnumEntityFX.steam_with_hiss}
 * 以 {@code CLOUD} 粒子 + {@code BLOCK_FIRE_EXTINGUISH} 音效落地（同
 * {@code EntityGelatinousSphere} 口径）。</p>
 */
public class EntityMITEArrow extends EntityArrow {

    private static final String NBT_TYPE = "ArrowType";
    private static final String NBT_LAUNCHER_ENCHANTED = "LauncherWasEnchanted";
    private static final String NBT_MIN_DAMAGE = "MinDamage";
    private static final String NBT_DISPENSER = "ShotByDispenser";

    private ICPMArrows.Type arrowType = ICPMArrows.Type.FLINT;
    private boolean launcherWasEnchanted;
    private double minDamage = -1.0D;
    private boolean shotByDispenser;
    private int knockback;
    private Entity lastEntityHarmed;

    public EntityMITEArrow(World worldIn) {
        super(worldIn);
    }

    /** 供 1.12.2 {@code ItemArrow.createArrow} 使用：位置与速度由调用方（发射器等）设置。 */
    public EntityMITEArrow(World worldIn, ICPMArrows.Type type) {
        super(worldIn);
        this.arrowType = type;
        setDamage(type.getDamage());
    }

    public EntityMITEArrow(World worldIn, double x, double y, double z, ICPMArrows.Type type) {
        super(worldIn, x, y, z);
        this.arrowType = type;
        setDamage(type.getDamage());
        this.shotByDispenser = true;
    }

    /**
     * R196 {@code EntityArrow.java:142-175}：玩家/生物手持弓发射。
     *
     * @param velocity R196 的 {@code velocity}（{@code ItemBow} 传入 {@code fraction_pulled * 2.0f}），
     *                 本构造内部再乘 {@code 1.5f} 成为实际初速
     */
    public EntityMITEArrow(World worldIn, EntityLivingBase shooter, ICPMArrows.Type type,
                           float velocity, boolean launcherWasEnchanted) {
        super(worldIn, shooter);
        this.arrowType = type;
        this.launcherWasEnchanted = launcherWasEnchanted;
        setDamage(type.getDamage());

        float wander;
        if (shooter instanceof EntityPlayer) {
            int effectiveLevel = ((EntityPlayer) shooter).experienceLevel;
            ItemStack launcher = shooter.getHeldItemMainhand();
            int trueFlight = EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.TRUE_FLIGHT, launcher);
            // R196 getEnchantmentLevelFractionOfInteger(true_flight, launcher, 40) = 8 * level（满级 40）
            effectiveLevel += trueFlight * 8;
            wander = effectiveLevel < 0
                    ? 5.0F + (float) effectiveLevel * -0.5F
                    : (float) (0.5D + 4.5D / Math.pow(0.8D + (effectiveLevel + 1) / 5.0D, 2.0D));
        } else {
            wander = 1.0F;
        }
        if (isSuspendedInLiquid(shooter)) {
            wander *= 2.0F;
        }

        float yawRad = shooter.rotationYaw / 180.0F * (float) Math.PI;
        float pitchRad = shooter.rotationPitch / 180.0F * (float) Math.PI;
        this.motionX = -MathHelper.sin(yawRad) * MathHelper.cos(pitchRad);
        this.motionZ = MathHelper.cos(yawRad) * MathHelper.cos(pitchRad);
        this.motionY = -MathHelper.sin(pitchRad);

        float speed = velocityWithBowBonus(shooter, velocity * 1.5F);
        shoot(this.motionX, this.motionY, this.motionZ, speed, wander);
    }

    /** R196 {@code EntityArrow.setThrowableHeading:191-198}：秘银弓 ×1.25、古金属弓 ×1.1（仅玩家）。 */
    private static float velocityWithBowBonus(EntityLivingBase shooter, float speed) {
        if (!(shooter instanceof EntityPlayer)) {
            return speed;
        }
        ItemStack launcher = shooter.getHeldItemMainhand();
        if (launcher.isEmpty()) {
            return speed;
        }
        String name = launcher.getItem().getRegistryName() == null
                ? "" : launcher.getItem().getRegistryName().getPath();
        if ("bow_mithril".equals(name)) {
            return speed * 1.25F;
        }
        if ("ancient_metal_bow".equals(name)) {
            return speed * 1.10F;
        }
        return speed;
    }

    /** R196 {@code Entity.isSuspendedInLiquid()} 的 1.12.2 近似：离地且浸在液体中。 */
    private static boolean isSuspendedInLiquid(EntityLivingBase entity) {
        if (entity.getRidingEntity() != null || entity.onGround) {
            return false;
        }
        if (!entity.isInWater() && !entity.isInLava()) {
            return false;
        }
        BlockPos below = new BlockPos(entity.posX, entity.getEntityBoundingBox().minY - 0.2D, entity.posZ);
        return !entity.world.getBlockState(below).getMaterial().isSolid();
    }

    public ICPMArrows.Type getArrowType() {
        return arrowType;
    }

    public void setMinDamage(double minDamage) {
        this.minDamage = minDamage;
    }

    public void setShotByDispenser(boolean shotByDispenser) {
        this.shotByDispenser = shotByDispenser;
    }

    @Override
    public void setKnockbackStrength(int knockbackStrengthIn) {
        super.setKnockbackStrength(knockbackStrengthIn);
        this.knockback = knockbackStrengthIn;
    }

    /** R196 {@code Item.java:1728-1730}：箭杆恒为木材且木怕酸，故全部箭怕酸。 */
    public boolean isHarmedByAcid() {
        return true;
    }

    @Override
    protected ItemStack getArrowStack() {
        return ICPMArrows.stack(arrowType, 1);
    }

    /** 供自检读取拾取时返回的箭种。 */
    public ItemStack getArrowItemStack() {
        return getArrowStack();
    }

    @Override
    protected void onHit(RayTraceResult raytraceResult) {
        Entity entityHit = raytraceResult.entityHit;
        if (entityHit == null) {
            super.onHit(raytraceResult);
            return;
        }
        if (this.world.isRemote) {
            return;
        }
        // R196 :337-342：玩家免伤或同队玩家不受箭伤
        if (entityHit instanceof EntityPlayer) {
            EntityPlayer targetPlayer = (EntityPlayer) entityHit;
            if (targetPlayer.capabilities.disableDamage
                    || (this.shootingEntity instanceof EntityPlayer
                        && !((EntityPlayer) this.shootingEntity).canAttackPlayer(targetPlayer))) {
                return;
            }
        }

        float speed = MathHelper.sqrt(this.motionX * this.motionX
                + this.motionY * this.motionY + this.motionZ * this.motionZ);
        float damageMultiplier = 1.0F;
        if (entityHit instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entityHit;
            if (living.getCreatureAttribute() == net.minecraft.entity.EnumCreatureAttribute.UNDEAD
                    && this.arrowType == ICPMArrows.Type.SILVER) {
                // R196 :355-357：银箭对亡灵 ×1.25（+25%）
                damageMultiplier *= 1.25F;
            }
            if (entityHit instanceof EntitySkeleton) {
                damageMultiplier *= 0.25F;
            }
        }
        float amount = speed * (float) getDamage() * damageMultiplier;
        if (this.minDamage >= 0.0D) {
            // R196 :363-377：骷髅/长死者/守卫射出的箭有伤害下限，非附魔弓恒取下限
            if (amount < (float) this.minDamage || !this.launcherWasEnchanted) {
                amount = (float) this.minDamage;
            }
        } else if (this.shotByDispenser) {
            float dispenserMin = this.arrowType.getDamage() * 2.0F + 2.0F;
            if (amount < dispenserMin) {
                amount = dispenserMin;
            }
        }
        if (getIsCritical()) {
            // R196 :378-380
            amount *= 1.5F + this.rand.nextFloat() * 0.5F;
        }
        DamageSource source = DamageSource.causeArrowDamage(
                this, this.shootingEntity == null ? this : this.shootingEntity);

        boolean acidDestroyed = false;
        if (this.isBurning() && !(entityHit instanceof EntityEnderman)) {
            // R196 :383-397
            if (entityHit instanceof EntityGelatinousCube) {
                if (speed < 1.0F) {
                    entityHit.attackEntityFrom(DamageSource.IN_FIRE, 1.0F);
                    this.extinguish();
                } else {
                    amount += 1.0F;
                    steamWithHiss(entityHit);
                }
            } else {
                entityHit.setFire(5);
            }
        }
        if (entityHit instanceof EntityGelatinousCube
                && ((EntityGelatinousCube) entityHit).isAcidic()
                && isHarmedByAcid()) {
            // R196 :398-403：箭杆为木材，全部怕酸
            steamWithHiss(this);
            this.setDead();
            acidDestroyed = true;
        }
        if (entityHit instanceof EntitySkeleton && this.shootingEntity instanceof EntitySkeleton) {
            this.setDead();
        }
        if (entityHit == this.lastEntityHarmed) {
            return;
        }
        if (speed < 1.0F) {
            bounceBack();
            return;
        }
        boolean hurt = entityHit.attackEntityFrom(source, amount);
        if (!hurt) {
            bounceBack();
            return;
        }
        this.lastEntityHarmed = entityHit;
        if (entityHit instanceof EntityLivingBase) {
            EntityLivingBase living = (EntityLivingBase) entityHit;
            if (this.shootingEntity instanceof EntityLivingBase) {
                ((EntityLivingBase) this.shootingEntity).setRevengeTarget(living);
            }
            living.setArrowCountInEntity(living.getArrowCountInEntity() + 1);
            if (this.knockback > 0) {
                float horizontal = MathHelper.sqrt(this.motionX * this.motionX + this.motionZ * this.motionZ);
                if (horizontal > 0.0F) {
                    living.addVelocity(this.motionX * this.knockback * 0.6D / horizontal,
                            0.1D, this.motionZ * this.knockback * 0.6D / horizontal);
                }
            }
            if (this.shootingEntity instanceof EntityLivingBase) {
                EnchantmentHelper.applyThornEnchantments(living, (EntityLivingBase) this.shootingEntity);
                EnchantmentHelper.applyArthropodEnchantments((EntityLivingBase) this.shootingEntity, living);
            }
            this.arrowHit(living);
            if (this.shootingEntity instanceof EntityPlayerMP
                    && entityHit instanceof EntityPlayer
                    && this.shootingEntity != entityHit) {
                ((EntityPlayerMP) this.shootingEntity).connection.sendPacket(
                        new SPacketChangeGameState(6, 0.0F));
            }
        }
        playSound(SoundEvents.ENTITY_ARROW_HIT, 1.0F, 1.2F / (this.rand.nextFloat() * 0.2F + 0.9F));
        if (!acidDestroyed && !(entityHit instanceof EntityEnderman)) {
            this.setDead();
        }
    }

    private void bounceBack() {
        this.motionX *= -0.1D;
        this.motionY *= -0.1D;
        this.motionZ *= -0.1D;
        this.rotationYaw += 180.0F;
        this.prevRotationYaw += 180.0F;
    }

    /** R196 {@code NetClientHandler.java:1769-1771} 的 {@code steam_with_hiss}。 */
    private void steamWithHiss(Entity target) {
        if (!(this.world instanceof WorldServer)) {
            return;
        }
        double centerY = target.getEntityBoundingBox().minY + target.height / 2.0D;
        ((WorldServer) this.world).spawnParticle(EnumParticleTypes.CLOUD,
                target.posX, centerY, target.posZ,
                target.isInWater() ? 10 : 5, 0.25D, 0.25D, 0.25D, 0.02D);
        this.world.playSound(null, target.posX, centerY, target.posZ,
                SoundEvents.BLOCK_FIRE_EXTINGUISH, net.minecraft.util.SoundCategory.NEUTRAL,
                0.7F, 1.6F + (this.rand.nextFloat() - this.rand.nextFloat()) * 0.4F);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setString(NBT_TYPE, this.arrowType.getName());
        compound.setBoolean(NBT_LAUNCHER_ENCHANTED, this.launcherWasEnchanted);
        compound.setDouble(NBT_MIN_DAMAGE, this.minDamage);
        compound.setBoolean(NBT_DISPENSER, this.shotByDispenser);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        if (compound.hasKey(NBT_TYPE)) {
            ICPMArrows.Type type = ICPMArrows.getByName(compound.getString(NBT_TYPE));
            if (type != null) {
                this.arrowType = type;
            }
        }
        this.launcherWasEnchanted = compound.getBoolean(NBT_LAUNCHER_ENCHANTED);
        this.minDamage = compound.hasKey(NBT_MIN_DAMAGE) ? compound.getDouble(NBT_MIN_DAMAGE) : -1.0D;
        this.shotByDispenser = compound.getBoolean(NBT_DISPENSER);
    }
}
