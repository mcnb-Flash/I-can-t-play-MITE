package name.icpm.feature.cubic;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;

import java.util.List;

/**
 * R196 {@code EntityCubic} 的 1.12.2 移植（{@code EntityCubic.java:1-527}）。
 *
 * <p>MITE 把 1.6.4 的 {@code EntitySlime} 拆成了三层：
 * {@code EntityCubic}（几何体通用）→ {@code EntityGelatinousCube}（会溶解方块/物品的胶质体）
 * → 具体种类。1.12.2 没有这套层级，本类是照 R196 重建的抽象基类。</p>
 *
 * <p><b>本类负责</b>：尺寸档位（1/2/4）、挤压动画（squish）、跳跃节奏、死亡分裂、
 * 接触伤害与攻击力（尺寸 × 类型倍率）、生成条件。</p>
 *
 * <p><b>平台口径</b>（1.12.2 无对应表达手段，按语义等价处理）：
 * <ul>
 *   <li>R196 {@code getNavigator().setAvoidsWater(true)} —— 1.12.2 的 {@code EntitySlime}
 *       继承链上没有寻路器（{@code EntityLiving} 无 navigator），本类全部移动靠跳跃驱动，
 *       本就不过水，故不设。</li>
 *   <li>R196 {@code updateEntityActionState()} 是 {@code EntityLiving} 的可覆写虚方法；
 *       1.12.2 里它被声明为 {@code protected final}（javap 实证），无法覆写。
 *       故本类自建 {@link #updateCubicActionState()}，由 {@link #travel} 在移动前一刻调用，
 *       保证 {@code moveForward}/{@code moveStrafing} 在同一 tick 生效。</li>
 *   <li>R196 {@code World.getClosestPrey} / {@code Entity.isTrueAnimal} 在本工程
 *       已由 {@code ICPMMobPrey} 承担。</li>
 * </ul>
 */
public abstract class EntityCubic extends EntityLiving implements IMob {

    public float squishAmount;
    public float squishFactor;
    public float prevSquishFactor;

    private int slimeJumpDelay;
    private EntityItem lastTargettedItem;
    private EntityLivingBase lastTargettedNonPlayer;

    private static final DataParameter<Byte> SIZE =
            EntityDataManager.createKey(EntityCubic.class, DataSerializers.BYTE);

    public EntityCubic(World world) {
        super(world);
        int size = 1 << this.rand.nextInt(3);
        this.setSize(size);
        this.slimeJumpDelay = this.getJumpDelay(null);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(SIZE, (byte) 1);
    }

    /** R196 {@code getTicksExistedWithOffset()}：{@code Entity.java:353}，{@code ticksExisted + entityId * 47}。 */
    protected final int getTicksExistedWithOffset() {
        return this.ticksExisted + this.getEntityId() * 47;
    }

    /** R196 {@code setSize(int)}：{@code EntityCubic.java:72}。 */
    protected void setSize(int size) {
        this.dataManager.set(SIZE, (byte) size);
        this.updateSize();
        this.setPosition(this.posX, this.posY, this.posZ);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(size * size);
        this.setHealth(this.getMaxHealth());
    }

    /** R196 {@code updateSize()}：边长 = 尺寸的一半。 */
    private void updateSize() {
        this.setSize(0.5F * (float) this.getSize(), 0.5F * (float) this.getSize());
    }

    public int getSize() {
        return this.dataManager.get(SIZE);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        nbt.setInteger("Size", this.getSize() - 1);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        this.setSize(nbt.getInteger("Size") + 1);
    }

    public abstract EnumParticleTypes getSquishParticle();

    protected SoundEvent getJumpSound() {
        return this.getSize() > 1 ? SoundEvents.ENTITY_SLIME_JUMP : SoundEvents.ENTITY_SMALL_SLIME_JUMP;
    }

    // ------------------------------------------------------------------
    // 每 tick
    // ------------------------------------------------------------------

    /**
     * R196 {@code onUpdate_()}：{@code EntityCubic.java:107-145}。
     *
     * <p>顺序照抄：和平难度自杀 → 挤压插值 → 父类更新 → 落地/起跳判定 → 衰减 → 客户端同步尺寸。</p>
     */
    @Override
    public void onLivingUpdate() {
        if (!this.world.isRemote && this.world.getDifficulty() == EnumDifficulty.PEACEFUL
                && this.getSize() > 0) {
            this.setDead();
        }
        this.prevSquishFactor = this.squishFactor;
        this.squishFactor += (this.squishAmount - this.squishFactor) * 0.5F;
        boolean wasOnGround = this.onGround;
        super.onLivingUpdate();

        if (this.isOoze() && wasOnGround) {
            this.squishAmount = 0.0F + MathHelper.sin((float) this.getTicksExistedWithOffset() / 3.0F) * 0.1F;
            return;
        }
        if (this.isGelatinousCube() && this.getAsEntityGelatinousCube().isFeeding()) {
            this.squishAmount = 0.0F + MathHelper.sin((float) this.getTicksExistedWithOffset() / 5.0F) * 0.1F;
            return;
        }
        if (this.onGround && !wasOnGround) {
            int size = this.getSize();
            for (int i = 0; i < size * 8; ++i) {
                float angle = this.rand.nextFloat() * (float) Math.PI * 2.0F;
                float spread = this.rand.nextFloat() * 0.5F + 0.5F;
                float dx = MathHelper.sin(angle) * (float) size * 0.5F * spread;
                float dz = MathHelper.cos(angle) * (float) size * 0.5F * spread;
                this.world.spawnParticle(this.getSquishParticle(),
                        this.posX + (double) dx, this.getEntityBoundingBox().minY, this.posZ + (double) dz,
                        0.0D, 0.0D, 0.0D);
            }
            if (this.makesSoundOnLand()) {
                this.playSound(this.getJumpSound(), this.getSoundVolume(),
                        ((this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F + 1.0F) / 0.8F);
            }
            this.squishAmount = -0.5F;
        } else if (!this.onGround && wasOnGround) {
            this.squishAmount = 1.0F;
        }
        this.alterSquishAmount();
        if (this.world.isRemote) {
            this.updateSize();
        }
    }

    /**
     * 把 R196 {@code updateEntityActionState()} 挂到 1.12.2 的移动前一刻。
     *
     * <p>1.12.2 {@code EntityLivingBase.onLivingUpdate} 的调用顺序实证：
     * {@code updateEntityActionState()}（仅服务端，offset 353）→ {@code travel}(532)。
     * 由于前者在 1.12.2 是 final，这里改在 {@code travel} 入口调用，时机完全等价。</p>
     */
    @Override
    public void travel(float strafe, float forward, float friction) {
        if (!this.world.isRemote) {
            this.updateCubicActionState();
        }
        super.travel(this.moveStrafing, this.moveForward, friction);
    }

    public abstract boolean attacksAnimals();

    public abstract boolean attacksVillagers();

    public boolean seeksItems() {
        return this.isGelatinousCube();
    }

    /** R196 {@code preysUpon}：{@code EntityCubic.java:156}。 */
    protected final boolean preysUpon(Entity entity) {
        return this.attacksAnimals() && name.icpm.feature.mob.ICPMMobPrey.isTrueAnimal(entity)
                || this.attacksVillagers() && entity instanceof net.minecraft.entity.passive.EntityVillager;
    }

    public boolean triesToDamageOnContact(Entity entity) {
        return entity instanceof EntityPlayer || this.preysUpon(entity);
    }

    /**
     * R196 {@code getClosestDissolvableEntityItem}：{@code EntityCubic.java:164-183}。
     *
     * <p>1.12.2 无 {@code canPathTo} 与 {@code EntitySenses} 的等价物在无寻路器实体上，
     * {@code requires_path} 恒按「可达」处理（本类实体本就只能跳跃贴地移动）。</p>
     */
    public EntityItem getClosestDissolvableEntityItem(double maxDistance, boolean requiresLineOfSight,
                                                      boolean requiresPath) {
        AxisAlignedBB box = this.getEntityBoundingBox().grow(maxDistance, maxDistance, maxDistance);
        List<EntityItem> items = this.world.getEntitiesWithinAABB(EntityItem.class, box);
        if (items.isEmpty()) {
            return null;
        }
        EntityItem closestItem = null;
        float closestDistance = 0.0F;
        for (EntityItem entityItem : items) {
            if (entityItem.isDead || !ICPMItemDissolve.isHarmedBy(entityItem.getItem(),
                    this.getAsEntityGelatinousCube().getDissolveType())) {
                continue;
            }
            BlockPos pos = new BlockPos(entityItem);
            if (ICPMDissolve.getDissolvePeriod(this.world, pos,
                    this.getAsEntityGelatinousCube().getDissolveType()) == ICPMDissolve.NEVER) {
                continue;
            }
            if (requiresLineOfSight && !this.getEntitySenses().canSee(entityItem)) {
                continue;
            }
            float distance = this.getDistance(entityItem);
            if (closestItem != null && distance >= closestDistance) {
                continue;
            }
            closestItem = entityItem;
            closestDistance = distance;
        }
        return closestItem;
    }

    /**
     * R196 {@code updateEntityActionState()}：{@code EntityCubic.java:186-280}。
     *
     * <p>目标选择 → 胶质体进食判定 → 移动模式（软泥平推 / 跳跃）→ 站立方块腐蚀。</p>
     */
    protected void updateCubicActionState() {
        this.despawnEntity();

        double range = this.isOoze() ? 32.0D : 16.0D;
        Entity target = this.world.getNearestAttackablePlayer(this, range, range);
        if (target == null) {
            target = this.world.getNearestAttackablePlayer(this, 8.0D, 8.0D);
        }
        if (target == null && this.isGelatinousCube()
                && !this.getAsEntityGelatinousCube().isBlockFeedingCountdownAboveZero()) {
            EntityGelatinousCube cube = this.getAsEntityGelatinousCube();
            if (this.seeksItems()) {
                if (this.getTicksExistedWithOffset() % 20 == 0) {
                    this.lastTargettedItem = this.getClosestDissolvableEntityItem(8.0D, true, false);
                }
                if (this.lastTargettedItem != null) {
                    if (this.lastTargettedItem.isDead) {
                        this.lastTargettedItem = null;
                    } else {
                        target = this.lastTargettedItem;
                    }
                }
            }
            if (target == null && !cube.isFeeding()) {
                if (this.getTicksExistedWithOffset() % 20 == 0) {
                    this.lastTargettedNonPlayer = name.icpm.feature.mob.ICPMMobPrey.getClosestPrey(
                            this, 8.0D, false, false, e -> this.preysUpon(e));
                }
                if (this.lastTargettedNonPlayer != null) {
                    if (this.lastTargettedNonPlayer.isDead || this.lastTargettedNonPlayer.getHealth() <= 0.0F) {
                        this.lastTargettedNonPlayer = null;
                    } else {
                        target = this.lastTargettedNonPlayer;
                    }
                }
            }
        }

        boolean moveLikeAnOoze = this.isOoze() || this.isGelatinousCube() && target instanceof EntityItem
                && this.getEntityBoundingBox().intersects(
                        target.getEntityBoundingBox().grow(0.0D, 0.0D, 0.0D).offset(0, 0, 0).expand(1.5D, 0, 1.5D));
        boolean moveSlowly = false;
        if (!moveLikeAnOoze && this.isGelatinousCube()
                && !this.world.getCollisionBoxes(this,
                        this.getEntityBoundingBox().offset(0.0D, 0.25D, 0.0D)).isEmpty()) {
            moveLikeAnOoze = true;
            moveSlowly = true;
        }
        if (target != null) {
            this.faceEntity(target, 10.0F, 20.0F);
        }

        if (this.isGelatinousCube()) {
            EntityGelatinousCube cube = this.getAsEntityGelatinousCube();
            if (target instanceof EntityPlayer) {
                cube.setBlockFeedingCountdown(0);
                cube.setItemFeedingCountdown(0);
            } else {
                boolean touchingTargetItem = target instanceof EntityItem
                        && this.getEntityBoundingBox().intersects(target.getEntityBoundingBox());
                if (touchingTargetItem || cube.isFeeding()) {
                    if (this.onGround) {
                        this.moveStrafing = 0.0F;
                        if (!touchingTargetItem || this.collidedHorizontally
                                || target != null && this.getEntityBoundingBox().intersects(
                                        target.getEntityBoundingBox().grow(-0.5D, 0.0D, -0.5D))) {
                            this.moveForward = 0.0F;
                        }
                    }
                    return;
                }
            }
        }

        if (target != null && this.slimeJumpDelay > this.getJumpDelay(target)) {
            this.slimeJumpDelay = this.getJumpDelay(target);
        }
        if (moveLikeAnOoze) {
            this.moveStrafing = 0.0F;
            this.moveForward = target == null ? 0.15F : 0.25F;
            if (moveSlowly) {
                this.moveForward *= 0.65F;
            }
        } else if (this.onGround && this.slimeJumpDelay-- <= 0) {
            this.slimeJumpDelay = this.getJumpDelay(target);
            this.isJumping = true;
            if (this.makesSoundOnJump()) {
                this.playSound(this.getJumpSound(), this.getSoundVolume(),
                        ((this.rand.nextFloat() - this.rand.nextFloat()) * 0.2F + 1.0F) * 0.8F);
            }
            this.moveStrafing = 1.0F - this.rand.nextFloat() * 2.0F;
            this.moveForward = 1.0F * this.getSize();
        } else {
            this.isJumping = false;
            if (this.onGround) {
                this.moveForward = 0.0F;
                this.moveStrafing = 0.0F;
            }
        }

        // R196：酸性/岩浆胶体站在方块上时腐蚀脚下（Block.onContactWithAcid）
        if (this.onGround && (this.isAcidic() || this.isMagmaCube())) {
            BlockPos below = new BlockPos(this.posX, this.getEntityBoundingBox().minY - 0.01D, this.posZ);
            if (this.world.getBlockState(below).getMaterial().isSolid()) {
                ICPMDissolve.destroyBlockWithoutDroppingItem(this.world, below, this.isAcidic());
            }
        }
    }

    protected void alterSquishAmount() {
        this.squishAmount *= 0.6F;
    }

    public abstract int getJumpDelay(Entity target);

    public abstract EntityCubic createInstance();

    /**
     * R196 {@code setDead()}：{@code EntityCubic.java:290-309}。
     *
     * <p>燃烧时不分裂（R196 首行 {@code if (isBurning()) { super.setDead(); return; }}）；
     * 尺寸 &gt; 1 且已死时分裂成 2~4 只半尺寸个体。</p>
     */
    @Override
    public void setDead() {
        if (this.isBurning()) {
            super.setDead();
            return;
        }
        int size = this.getSize();
        if (!this.world.isRemote && size > 1 && this.getHealth() <= 0.0F) {
            int count = 2 + this.rand.nextInt(3);
            for (int i = 0; i < count; ++i) {
                float dx = ((float) (i % 2) - 0.5F) * (float) size / 4.0F;
                float dz = ((float) (i / 2) - 0.5F) * (float) size / 4.0F;
                EntityCubic child = this.createInstance();
                child.setSize(size / 2);
                child.setLocationAndAngles(this.posX + (double) dx, this.posY + 0.5D,
                        this.posZ + (double) dz, this.rand.nextFloat() * 360.0F, 0.0F);
                this.world.spawnEntity(child);
            }
        }
        super.setDead();
    }

    /** R196 {@code getReachSquared()}：{@code EntityCubic.java:316-327}，尺寸越大有效接触半径占比越小。 */
    private float getReachSquared() {
        int size = this.getSize();
        float reach = (float) size * 0.6F;
        if (size == 1) {
            reach *= 1.1F;
        } else if (size == 2) {
            reach *= 0.9F;
        } else if (size >= 3) {
            reach *= 0.7F;
        }
        return reach * reach;
    }

    /** R196 {@code onCollideWithPlayer_}：{@code EntityCubic.java:330-339}。 */
    @Override
    public void onCollideWithPlayer(EntityPlayer player) {
        if (this.getDistanceSq(player) <= (double) this.getReachSquared() && this.canEntityBeSeen(player)) {
            if (this.slowsPlayerOnContact()) {
                name.icpm.feature.cubic.ICPMGelatinousContact.setCollided(player, true);
            }
            if (!this.world.isRemote) {
                this.attackEntityAsMob(player);
            }
        }
    }

    /** R196 {@code collideWithEntity}：{@code EntityCubic.java:342-347}。 */
    @Override
    public void applyEntityCollision(Entity entity) {
        if (!this.world.isRemote && this.triesToDamageOnContact(entity)
                && !(entity instanceof EntityPlayer)
                && this.getDistanceSq(entity) <= (double) this.getReachSquared()
                && this.canEntityBeSeen(entity)) {
            this.attackEntityAsMob(entity);
        }
        super.applyEntityCollision(entity);
    }

    /**
     * R196 {@code attackEntityAsMob}：{@code EntityCubic.java:350-372}。
     *
     * <p>1.12.2 的 {@code attackEntityAsMob} 返回 {@code boolean}（而不是 R196 的
     * {@code EntityDamageResult}），「是否造成有效伤害」用它表达。</p>
     */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        if (!this.triesToDamageOnContact(target)) {
            return false;
        }
        boolean damaged = target.attackEntityFrom(
                DamageSource.causeMobDamage(this), (float) this.getAttackStrength());
        if (!damaged) {
            return false;
        }
        if (this.isGelatinousCube()) {
            EntityGelatinousCube cube = this.getAsEntityGelatinousCube();
            if (target instanceof EntityPlayer) {
                // R196 EntityCubic.java:361 → EntityPlayer.dealDamageToInventory
                ICPMGelatinousContact.damagePlayerInventory((EntityPlayer) target,
                        0.05F * (float) this.getSize(), (float) this.getAttackStrength());
            }
            // R196：红团块命中且确实掉血 → 缓慢 V 50 tick
            if (this.isBlob() && target instanceof EntityLivingBase) {
                ((EntityLivingBase) target).addPotionEffect(new PotionEffect(
                        net.minecraft.init.MobEffects.SLOWNESS, 50, 5));
            }
        }
        if (this.isMagmaCube() && this.rand.nextInt(10) < this.getSize() * 2) {
            target.setFire(this.getSize() * 3);
        }
        return true;
    }

    public boolean slowsPlayerOnContact() {
        return true;
    }

    public abstract int getAttackStrengthMultiplierForType();

    /** R196 {@code getAttackStrength()}：尺寸 × 类型倍率。 */
    protected final int getAttackStrength() {
        return this.getSize() * this.getAttackStrengthMultiplierForType();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.getSize() > 1 ? SoundEvents.ENTITY_SLIME_HURT : SoundEvents.ENTITY_SMALL_SLIME_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.getSize() > 1 ? SoundEvents.ENTITY_SLIME_DEATH : SoundEvents.ENTITY_SMALL_SLIME_DEATH;
    }

    /** R196 {@code getDropItemId()} 默认 0；本类不掉落，掉落由各子类在 {@code dropFewItems} 处理。 */
    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
        // 默认无掉落（R196 EntityCubic.getDropItemId() 返回 0）
    }

    @Override
    protected net.minecraft.util.ResourceLocation getLootTable() {
        return null;
    }

    /**
     * R196 {@code getCanSpawnHere(boolean)}：{@code EntityCubic.java:399-421}。
     *
     * <p>胶质体（非史莱姆）走一套；史莱姆/岩浆怪走「平坦世界 1/4 + 沼泽月相 + 深层 1%」三重骰。</p>
     */
    @Override
    public boolean getCanSpawnHere() {
        if (this.isGelatinousCube() && !this.isSlime()) {
            // R196 EntityCubic.java:402：酸性胶质体只长在石头表面
            BlockPos below = new BlockPos(this.posX, this.getEntityBoundingBox().minY - 0.01D, this.posZ);
            if (this.isAcidic() && this.world.getBlockState(below).getBlock()
                    != net.minecraft.init.Blocks.STONE) {
                return false;
            }
            return this.isValidLightLevel() && super.getCanSpawnHere();
        }
        if (this.world.getWorldType() == net.minecraft.world.WorldType.FLAT && this.rand.nextInt(4) != 1) {
            return false;
        }
        if (this.getSize() == 1
                || this.world.getDifficulty().getId() > 0) {
            BlockPos pos = new BlockPos(this.posX, this.posY, this.posZ);
            net.minecraft.world.biome.Biome biome =
                    this.world.getBiome(pos);
            if (biome == net.minecraft.init.Biomes.SWAMPLAND
                    && this.posY > 50.0D && this.posY < 70.0D
                    && this.rand.nextFloat() < 0.5F
                    && this.rand.nextFloat() < this.world.getCurrentMoonPhaseFactor()
                    && this.world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, pos)
                    <= this.rand.nextInt(8)) {
                return super.getCanSpawnHere();
            }
            net.minecraft.world.chunk.Chunk chunk = this.world.getChunk(pos);
            if (this.rand.nextInt(10) == 0
                    && chunk.getRandomWithSeed(987234911L).nextInt(10) == 0
                    && this.posY < 40.0D) {
                return super.getCanSpawnHere();
            }
        }
        return false;
    }

    /**
     * 1.12.2 {@code EntityMob.isValidLightLevel()} 的等价（MITE 版只判「怪物黑暗门槛」）。
     *
     * <p>1.12.2 里该方法是 {@code EntityMob} 的实例方法，本类继承 {@code EntityLiving}
     * 拿不到，故按同样逻辑自实现。</p>
     */
    protected boolean isValidLightLevel() {
        BlockPos pos = new BlockPos(this.posX, this.getEntityBoundingBox().minY, this.posZ);
        if (this.world.getLightFor(net.minecraft.world.EnumSkyBlock.SKY, pos)
                > this.rand.nextInt(32)) {
            return false;
        }
        int light = this.world.getLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, pos);
        if (this.world.isThundering()) {
            int sky = this.world.getSkylightSubtracted();
            this.world.setSkylightSubtracted(10);
            light = this.world.getLightFromNeighbors(pos);
            this.world.setSkylightSubtracted(sky);
        }
        return light <= this.rand.nextInt(8);
    }

    @Override
    protected float getSoundVolume() {
        return 0.2F * (float) this.getSize();
    }

    @Override
    public int getVerticalFaceSpeed() {
        return 0;
    }

    protected boolean makesSoundOnJump() {
        return this.getSize() > 0;
    }

    protected boolean makesSoundOnLand() {
        return this.getSize() > 2;
    }

    @Override
    public boolean canBreatheUnderwater() {
        return false;
    }

    @Override
    protected int getExperiencePoints(EntityPlayer player) {
        return this.getExperienceValue();
    }

    /** R196 {@code getExperienceValue()}，各子类按尺寸/类型给值。 */
    public abstract int getExperienceValue();

    @Override
    public boolean isOnLadder() {
        return false;
    }

    @Override
    public boolean canBePushed() {
        return false;
    }

    // ---- R196 的类型判定（全部基于 instanceof，照抄） ----

    public final boolean isGelatinousCube() {
        return this instanceof EntityGelatinousCube;
    }

    public EntityGelatinousCube getAsEntityGelatinousCube() {
        return (EntityGelatinousCube) this;
    }

    public final boolean isSlime() {
        return this instanceof EntityMiteSlime;
    }

    public final boolean isJelly() {
        return this instanceof EntityJelly;
    }

    public final boolean isBlob() {
        return this instanceof EntityBlob;
    }

    public final boolean isOoze() {
        return this instanceof EntityOoze;
    }

    public final boolean isPudding() {
        return this instanceof EntityPudding;
    }

    public final boolean isMagmaCube() {
        return this instanceof EntityMiteMagmaCube;
    }

    public final boolean hasPepsin() {
        return this.isSlime() || this.isJelly() || this.isBlob();
    }

    public final boolean isAcidic() {
        return this.isOoze() || this.isPudding();
    }
}
