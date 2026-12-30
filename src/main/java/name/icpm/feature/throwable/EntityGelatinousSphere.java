package name.icpm.feature.throwable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import name.icpm.feature.cubic.ICPMDissolve;

/**
 * R196 {@code EntityGelatinousSphere}（1.12.2 移植，{@code EntityGelatinousSphere.java:18-112}）。
 *
 * <p>逐条对照：
 * <ul>
 *   <li>重力 {@code 0.07f}；</li>
 *   <li>命中实体（服务端）：伤害 = {@code 1.0f + item.getAttackDamage(subtype)}
 *       （即 2 / 3 / 4 / 4 / 5），伤害源 {@code causeThrownDamage}；若受击结果为
 *       {@code entityWasNegativelyAffected()}（1.12.2 即 {@code attackEntityFrom} 返回 true），
 *       对目标播 {@code steam_with_hiss} 特效；</li>
 *   <li>命中方块（服务端）：先按介质处理「面对的那个相邻方块」再处理「被命中的方块」，
 *       顺序与参数照抄（{@code Block.onContactWithPepsin/onContactWithAcid}，见
 *       {@link ICPMDissolve#onContactWithPepsin} / {@link ICPMDissolve#onContactWithAcid}）；
 *       最后对命中的方块调用 {@code onEntityCollidedWithBlock}（1.12.2 为
 *       {@code Block.onEntityCollision}）；</li>
 *   <li>喷 8 个按子型的粒子；</li>
 *   <li>{@code isAcidic() = subtype 3/4}、{@code hasPepsin() = 其余}，服务端 {@code setDead()}。</li>
 * </ul>
 *
 * <p><b>平台近似</b>：R196 的五种 {@code EnumParticle}（slime / ochre_jelly / crimson_blob /
 * gray_ooze / black_pudding）是自有粒子表；1.12.2 用子型 0 的原版 {@code SLIME} 粒子 +
 * 其余子型的 {@code ITEM_CRACK}（对应五色胶质球物品图标）近似，均经
 * {@code WorldServer.spawnParticle} 广播。
 */
public class EntityGelatinousSphere extends EntityThrowable {

    private static final DataParameter<Byte> SUBTYPE =
            EntityDataManager.createKey(EntityGelatinousSphere.class, DataSerializers.BYTE);

    private ItemGelatinousSphere item = ICPMThrowables.GELATINOUS_SPHERE;

    public EntityGelatinousSphere(World worldIn) {
        super(worldIn);
    }

    public EntityGelatinousSphere(World worldIn, ItemGelatinousSphere item, int subtype) {
        super(worldIn);
        this.item = item;
        this.setSubtype(subtype);
    }

    public EntityGelatinousSphere(World worldIn, EntityLivingBase thrower,
                                  ItemGelatinousSphere item, int subtype) {
        super(worldIn);
        this.item = item;
        this.setSubtype(subtype);
        this.thrower = thrower;
        ICPMThrowableHelper.throwFrom(this, thrower, 1.2F);
    }

    public EntityGelatinousSphere(World worldIn, double x, double y, double z,
                                  ItemGelatinousSphere item, int subtype) {
        super(worldIn, x, y, z);
        this.item = item;
        this.setSubtype(subtype);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(SUBTYPE, (byte) 0);
    }

    private void setSubtype(int subtype) {
        this.dataManager.set(SUBTYPE, (byte) ItemGelatinousSphere.clampSubtype(subtype));
    }

    public int getSubtype() {
        return ItemGelatinousSphere.clampSubtype(this.dataManager.get(SUBTYPE));
    }

    /** R196 {@code getModelItem()}。 */
    public Item getModelItem() {
        return this.item;
    }

    /** R196 {@code getModelSubtype()}。 */
    public int getModelSubtype() {
        return this.getSubtype();
    }

    public ICPMDissolve.Type getDamageType() {
        return this.item.getDamageType(this.getSubtype());
    }

    /** R196 {@code isAcidic()}：灰 / 黑子型。 */
    public boolean isAcidic() {
        return this.getDamageType() == ICPMDissolve.Type.ACID;
    }

    /** R196 {@code hasPepsin()}：绿 / 褐 / 红子型。 */
    public boolean hasPepsin() {
        return this.getDamageType() == ICPMDissolve.Type.PEPSIN;
    }

    @Override
    protected float getGravityVelocity() {
        return 0.07F;
    }

    @Override
    protected void onImpact(RayTraceResult result) {
        if (result == null) {
            return;
        }
        if (!this.world.isRemote && result.entityHit != null) {
            boolean negativelyAffected = result.entityHit.attackEntityFrom(
                    DamageSource.causeThrownDamage(this, this.getThrower()),
                    1.0F + (float) this.item.getAttackDamage(this.getSubtype()));
            if (negativelyAffected) {
                this.steamWithHiss(result.entityHit);
            }
        }
        if (!this.world.isRemote && result.typeOfHit == RayTraceResult.Type.BLOCK) {
            BlockPos pos = result.getBlockPos();
            EnumFacing face = result.sideHit;
            if (this.hasPepsin()) {
                BlockPos neighborPos = pos.offset(face);
                // R196: 先处理命中面外侧的相邻方块，再处理被命中的方块
                ICPMDissolve.onContactWithPepsin(this.world, neighborPos, face.getOpposite(), true);
                ICPMDissolve.onContactWithPepsin(this.world, pos, face, true);
            }
            if (this.isAcidic()) {
                BlockPos neighborPos = pos.offset(face);
                ICPMDissolve.onContactWithAcid(this.world, neighborPos, face.getOpposite(), true);
                ICPMDissolve.onContactWithAcid(this.world, pos, face, true);
            }
            // R196 命中方块后调用其 onEntityCollidedWithBlock（重新读取当前状态）
            net.minecraft.block.state.IBlockState state = this.world.getBlockState(pos);
            state.getBlock().onEntityCollision(this.world, pos, state, this);
        }
        this.spawnImpactParticles();
        if (!this.world.isRemote) {
            this.setDead();
        }
    }

    /**
     * R196 {@code entityFX(EnumEntityFX.steam_with_hiss)}（{@code NetClientHandler.java:1769-1771}）：
     * 目标在水中喷 10 团蒸汽、否则 5 团，并在脚底上方播 {@code random.fizz}
     * （0.7 音量，音高 1.6 ± 0.4）。1.12.2 以 {@code CLOUD} 粒子 + {@code BLOCK_FIRE_EXTINGUISH} 近似。
     */
    private void steamWithHiss(Entity target) {
        if (!(this.world instanceof WorldServer)) {
            return;
        }
        WorldServer ws = (WorldServer) this.world;
        double centerY = target.getEntityBoundingBox().minY + (double) target.height / 2.0D;
        ws.spawnParticle(EnumParticleTypes.CLOUD, target.posX, centerY, target.posZ,
                target.isInWater() ? 10 : 5, 0.25D, 0.25D, 0.25D, 0.02D);
        this.world.playSound(null, target.posX, centerY, target.posZ,
                SoundEvents.BLOCK_FIRE_EXTINGUISH, SoundCategory.NEUTRAL,
                0.7F, 1.6F + (this.world.rand.nextFloat() - this.world.rand.nextFloat()) * 0.4F);
    }

    private void spawnImpactParticles() {
        if (!this.world.isRemote && this.world instanceof WorldServer) {
            WorldServer ws = (WorldServer) this.world;
            int subtype = this.getSubtype();
            if (subtype == ItemGelatinousSphere.GREEN) {
                ws.spawnParticle(EnumParticleTypes.SLIME,
                        this.posX, this.posY, this.posZ, 8, 0.0D, 0.0D, 0.0D, 0.0D);
            } else {
                ws.spawnParticle(EnumParticleTypes.ITEM_CRACK,
                        this.posX, this.posY, this.posZ, 8, 0.0D, 0.0D, 0.0D, 0.0D,
                        Item.getIdFromItem(this.item), subtype);
            }
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setByte("SphereSubtype", (byte) this.getSubtype());
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        if (compound.hasKey("SphereSubtype", 99)) {
            this.setSubtype(compound.getByte("SphereSubtype"));
        }
    }
}
