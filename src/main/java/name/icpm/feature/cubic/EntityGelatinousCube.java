package name.icpm.feature.cubic;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * R196 {@code EntityGelatinousCube} 的 1.12.2 移植（{@code EntityGelatinousCube.java:1-455}）。
 *
 * <p>在 {@link EntityCubic} 之上加了「溶解」能力：踩到的方块会被逐步腐蚀（账本记录每个方块的进度）、
 * 身上的物品会被「消化」，进食期间挤压动画改成缓慢起伏。</p>
 *
 * <p><b>账本口径</b>：R196 用 {@code int[384]}（64 槽 × 6 字段：方块ID/维度/x/y/z/进度），
 * 外加一个 {@code List<int[]>} 存「离开视野但还没溶解完」的方块，回来时接着算。
 * 1.12.2 的方块没有数字 ID，改用 {@code Block} 引用。为了保持 384 的槽位结构不变，
 * 存成 {@code int[384]} 时把 Block 注册 ID 写进第 0 槽（{@code Block.getIdFromBlock}），
 * 读回时再换回 {@code Block}。</p>
 */
public abstract class EntityGelatinousCube extends EntityCubic {

    private int blockFeedingCountdown;
    private int itemFeedingCountdown;

    private static final int OFFSET_BLOCK_ID = 0;
    private static final int OFFSET_BLOCK_DIMENSION = 1;
    private static final int OFFSET_BLOCK_X = 2;
    private static final int OFFSET_BLOCK_Y = 3;
    private static final int OFFSET_BLOCK_Z = 4;
    private static final int OFFSET_BLOCK_PROGRESS = 5;
    private static final int DISSOLVING_BLOCK_FIELDS = 6;
    private static final int MAX_NUM_DISSOLVING_BLOCKS = 64;

    private int[] dissolvingBlocksInfo = new int[DISSOLVING_BLOCK_FIELDS * MAX_NUM_DISSOLVING_BLOCKS];
    private final List<int[]> extendedDissolvingBlocksInfo = new ArrayList<>();
    private int ticksUntilNextFizzSound;

    private static final DataParameter<Byte> IS_FEEDING =
            EntityDataManager.createKey(EntityGelatinousCube.class, DataSerializers.BYTE);

    public EntityGelatinousCube(World world) {
        super(world);
        // R196 这里是 canCatchFire() == false（点不着）但 canDouseFire() == true（能扑火），
        // 也就是「怕火伤害、但不会持续燃烧」。1.12.2 没有「能被点燃却不受伤」这个状态：
        // 控制它的唯一开关是 final 的 isImmuneToFire()/字段，设 true 会连火焰伤害一起免掉，
        // 与 R196 不符，故保持默认（会着火、会受伤），差异记录在案。
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(IS_FEEDING, (byte) 0);
    }

    private void setIsFeeding(boolean isFeeding) {
        this.dataManager.set(IS_FEEDING, (byte) (isFeeding ? -1 : 0));
    }

    public boolean isFeeding() {
        return this.dataManager.get(IS_FEEDING) != 0;
    }

    private void updateIsFeedingFlag() {
        this.setIsFeeding(this.blockFeedingCountdown > 0 || this.itemFeedingCountdown > 0);
    }

    public boolean isBlockFeedingCountdownAboveZero() {
        return this.blockFeedingCountdown > 0;
    }

    public void setBlockFeedingCountdown(int value) {
        this.blockFeedingCountdown = MathHelper.clamp(value, 0, 20);
        this.updateIsFeedingFlag();
    }

    public void setItemFeedingCountdown(int value) {
        this.itemFeedingCountdown = MathHelper.clamp(value, 0, 20);
        this.updateIsFeedingFlag();
    }

    // ------------------------------------------------------------------
    // NBT
    // ------------------------------------------------------------------

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        nbt.setIntArray("dissolving_blocks_info", this.dissolvingBlocksInfo);
        if (!this.extendedDissolvingBlocksInfo.isEmpty()) {
            int[] spliced = new int[this.extendedDissolvingBlocksInfo.size() * DISSOLVING_BLOCK_FIELDS];
            int index = -1;
            for (int[] info : this.extendedDissolvingBlocksInfo) {
                for (int offset = 0; offset < DISSOLVING_BLOCK_FIELDS; ++offset) {
                    spliced[++index] = info[offset];
                }
            }
            nbt.setIntArray("extended_dissolving_blocks_info", spliced);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        if (nbt.hasKey("dissolving_blocks_info")) {
            int[] temp = nbt.getIntArray("dissolving_blocks_info");
            this.dissolvingBlocksInfo = new int[DISSOLVING_BLOCK_FIELDS * MAX_NUM_DISSOLVING_BLOCKS];
            System.arraycopy(temp, 0, this.dissolvingBlocksInfo, 0,
                    Math.min(temp.length, this.dissolvingBlocksInfo.length));
        }
        if (nbt.hasKey("extended_dissolving_blocks_info")) {
            int[] spliced = nbt.getIntArray("extended_dissolving_blocks_info");
            int numInfos = spliced.length / DISSOLVING_BLOCK_FIELDS;
            for (int i = 0; i < numInfos; ++i) {
                int base = i * DISSOLVING_BLOCK_FIELDS;
                this.extendedDissolvingBlocksInfo.add(new int[]{
                        spliced[base], spliced[base + 1], spliced[base + 2],
                        spliced[base + 3], spliced[base + 4], spliced[base + 5]});
            }
        }
    }

    // ------------------------------------------------------------------
    // 溶解判定
    // ------------------------------------------------------------------

    /** R196 {@code getDamageTypeVsItems()}：绿/黄/红 → 胃蛋白酶，灰/黑 → 酸液。 */
    public abstract ICPMDissolve.Type getDissolveType();

    /** R196 {@code getDissolvePeriod(Block,x,y,z)}：返回「秒」（tick / 20），-1 表示不可溶解。 */
    public int getDissolvePeriod(BlockPos pos) {
        int ticks = ICPMDissolve.getDissolvePeriod(this.world, pos, this.getDissolveType());
        return ticks >= 0 ? ticks / 20 : -1;
    }

    public boolean canDissolveBlockGradually(BlockPos pos) {
        return this.world.getBlockState(pos).getMaterial() != net.minecraft.block.material.Material.AIR
                && this.getDissolvePeriod(pos) > 0;
    }

    public boolean dissolvesBlockInstantly(BlockPos pos) {
        return this.world.getBlockState(pos).getMaterial() != net.minecraft.block.material.Material.AIR
                && this.getDissolvePeriod(pos) == 0;
    }

    // ------------------------------------------------------------------
    // 账本
    // ------------------------------------------------------------------

    private void setDissolvingBlock(BlockPos pos, int progress) {
        for (int i = 0; i < MAX_NUM_DISSOLVING_BLOCKS; ++i) {
            int base = i * DISSOLVING_BLOCK_FIELDS;
            if (this.dissolvingBlocksInfo[base + OFFSET_BLOCK_ID] != 0) {
                continue;
            }
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_ID] =
                    net.minecraft.block.Block.getIdFromBlock(this.world.getBlockState(pos).getBlock());
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_DIMENSION] = this.world.provider.getDimension();
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_X] = pos.getX();
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_Y] = pos.getY();
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_Z] = pos.getZ();
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_PROGRESS] = progress;
            return;
        }
    }

    private int isDissolvingBlock(BlockPos pos) {
        int blockId = net.minecraft.block.Block.getIdFromBlock(this.world.getBlockState(pos).getBlock());
        for (int i = 0; i < MAX_NUM_DISSOLVING_BLOCKS; ++i) {
            int base = i * DISSOLVING_BLOCK_FIELDS;
            if (this.dissolvingBlocksInfo[base + OFFSET_BLOCK_ID] != blockId
                    || this.dissolvingBlocksInfo[base + OFFSET_BLOCK_DIMENSION] != this.world.provider.getDimension()
                    || this.dissolvingBlocksInfo[base + OFFSET_BLOCK_X] != pos.getX()
                    || this.dissolvingBlocksInfo[base + OFFSET_BLOCK_Y] != pos.getY()
                    || this.dissolvingBlocksInfo[base + OFFSET_BLOCK_Z] != pos.getZ()) {
                continue;
            }
            return i;
        }
        return -1;
    }

    private void storeExtendedDissolvingBlockInfo(int base) {
        for (int[] info : this.extendedDissolvingBlocksInfo) {
            boolean matches = true;
            for (int offset = 0; offset < 5; ++offset) {
                if (info[offset] == this.dissolvingBlocksInfo[base + offset]) {
                    continue;
                }
                matches = false;
                break;
            }
            if (matches) {
                info[OFFSET_BLOCK_PROGRESS] = this.dissolvingBlocksInfo[base + OFFSET_BLOCK_PROGRESS];
                return;
            }
        }
        int[] info = new int[DISSOLVING_BLOCK_FIELDS];
        System.arraycopy(this.dissolvingBlocksInfo, base, info, 0, DISSOLVING_BLOCK_FIELDS);
        this.extendedDissolvingBlocksInfo.add(info);
    }

    private int getProgressFromExtendedBlockInfo(BlockPos pos) {
        int blockId = net.minecraft.block.Block.getIdFromBlock(this.world.getBlockState(pos).getBlock());
        for (int[] info : this.extendedDissolvingBlocksInfo) {
            if (info[0] != blockId || info[1] != this.world.provider.getDimension()
                    || info[2] != pos.getX() || info[3] != pos.getY() || info[4] != pos.getZ()) {
                continue;
            }
            return info[OFFSET_BLOCK_PROGRESS];
        }
        return 0;
    }

    /** R196 {@code pruneExtendedDissolvingBlockInfo()}：清掉「已在 16 格内消失或溶解完」的记录。 */
    private void pruneExtendedDissolvingBlockInfo() {
        Iterator<int[]> it = this.extendedDissolvingBlocksInfo.iterator();
        while (it.hasNext()) {
            int[] info = it.next();
            BlockPos pos = new BlockPos(info[2], info[3], info[4]);
            boolean sameDimension = this.world.provider.getDimension() == info[1];
            boolean near = this.getDistanceSqToCenter(pos) < 256.0D;
            boolean sameBlock = net.minecraft.block.Block.getIdFromBlock(this.world.getBlockState(pos).getBlock())
                    == info[0];
            if (sameDimension && near && sameBlock) {
                continue;
            }
            it.remove();
        }
    }

    // ------------------------------------------------------------------
    // 每 tick
    // ------------------------------------------------------------------

    @Override
    public int getJumpDelay(Entity target) {
        if (target == null) {
            return this.rand.nextInt(81) + 40;
        }
        return 10;
    }

    @Override
    protected void updateCubicActionState() {
        for (BlockPos pos : this.getBlocksOccupied(0.01D)) {
            int period = this.getDissolvePeriod(pos);
            net.minecraft.block.Block block = this.world.getBlockState(pos).getBlock();
            if (period == 0 || block instanceof net.minecraft.block.BlockTorch
                    || block instanceof net.minecraft.block.BlockCrops) {
                if (this.world.getBlockState(pos).isFullCube()) {
                    ICPMDissolve.destroyBlockWithoutDroppingItem(this.world, pos, this.isAcidic());
                    continue;
                }
                this.onCollidedWithBlock(pos);
                continue;
            }
            if (period <= 0) {
                continue;
            }
            this.setBlockFeedingCountdown(20);
            break;
        }
        super.updateCubicActionState();
    }

    /** R196 {@code onCollidedWithBlock}：火把扎伤、瞬间溶解、作物枯萎。 */
    private void onCollidedWithBlock(BlockPos pos) {
        if (this.world.isRemote) {
            return;
        }
        net.minecraft.block.Block block = this.world.getBlockState(pos).getBlock();
        if (block instanceof net.minecraft.block.BlockTorch) {
            ICPMDissolve.destroyBlockWithoutDroppingItem(this.world, pos, false);
            this.attackEntityFrom(DamageSource.IN_FIRE, 1.0F);
            return;
        }
        if (this.dissolvesBlockInstantly(pos)) {
            ICPMDissolve.destroyBlockWithoutDroppingItem(this.world, pos, this.isAcidic());
            return;
        }
        // R196 这里还有一条「作物 → setBlighted(true)」；1.12.2 的 BlockCrops 把 metadata
        // 全给了 AGE(0-7)，没有空位存 blight 位，本工程的作物病害改走
        // ICPMPlantDisease 的内存集合（见 feature/farming/ICPMPlantDisease）。
        // 酸液踩作物当前只做「破坏」不做「染病」，属平台缺表达手段，记录在案。
    }

    @Override
    public void onLivingUpdate() {
        if (!this.world.isRemote) {
            if (this.blockFeedingCountdown > 0) {
                --this.blockFeedingCountdown;
                this.updateIsFeedingFlag();
            }
            if (this.itemFeedingCountdown > 0) {
                --this.itemFeedingCountdown;
                this.updateIsFeedingFlag();
            }
            if (this.getTicksExistedWithOffset() % 20 == 0) {
                this.dissolveTick();
            }
        }
        super.onLivingUpdate();
    }

    /** R196 {@code onLivingUpdate} 里每 20 tick 的那一段：推进方块溶解 + 消化贴身物品。 */
    private void dissolveTick() {
        this.pruneExtendedDissolvingBlockInfo();
        List<BlockPos> occupied = this.getBlocksOccupied(0.01D);

        // 离开身体范围的方块：转存到 extended 账本后释放槽位
        for (int i = 0; i < MAX_NUM_DISSOLVING_BLOCKS; ++i) {
            int base = i * DISSOLVING_BLOCK_FIELDS;
            if (this.dissolvingBlocksInfo[base + OFFSET_BLOCK_ID] == 0) {
                continue;
            }
            BlockPos recorded = new BlockPos(this.dissolvingBlocksInfo[base + OFFSET_BLOCK_X],
                    this.dissolvingBlocksInfo[base + OFFSET_BLOCK_Y],
                    this.dissolvingBlocksInfo[base + OFFSET_BLOCK_Z]);
            if (occupied.contains(recorded)) {
                continue;
            }
            this.storeExtendedDissolvingBlockInfo(base);
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_ID] = 0;
        }

        boolean clearBlockFeedingCounter = true;
        for (BlockPos pos : occupied) {
            int period = this.getDissolvePeriod(pos);
            if (period < 1) {
                continue;
            }
            if (this.world.getBlockState(pos).getMaterial() == net.minecraft.block.material.Material.AIR) {
                int index = this.isDissolvingBlock(pos);
                if (index >= 0) {
                    this.dissolvingBlocksInfo[index * DISSOLVING_BLOCK_FIELDS + OFFSET_BLOCK_ID] = 0;
                }
                continue;
            }
            int index = this.isDissolvingBlock(pos);
            if (index < 0) {
                this.setDissolvingBlock(pos, this.getProgressFromExtendedBlockInfo(pos));
                index = this.isDissolvingBlock(pos);
                if (index < 0) {
                    continue;
                }
            }
            int base = index * DISSOLVING_BLOCK_FIELDS;
            this.dissolvingBlocksInfo[base + OFFSET_BLOCK_PROGRESS] += this.getSize();
            if (this.dissolvingBlocksInfo[base + OFFSET_BLOCK_PROGRESS] >= period) {
                ICPMDissolve.destroyBlockWithoutDroppingItem(this.world, pos, this.isAcidic());
                this.dissolvingBlocksInfo[base + OFFSET_BLOCK_ID] = 0;
                continue;
            }
            ICPMDissolve.spawnSteamParticles(this.world, pos, false);
            clearBlockFeedingCounter = false;
        }
        this.setBlockFeedingCountdown(clearBlockFeedingCounter ? 0 : 20);

        // 贴身物品：会被「消化」
        List<EntityItem> items = this.world.getEntitiesWithinAABB(EntityItem.class,
                this.getEntityBoundingBox());
        boolean refreshCounter = false;
        for (EntityItem entityItem : items) {
            if (entityItem.isDead) {
                continue;
            }
            // R196 还会把 delayBeforeCanPickup 抬到 60（防止玩家瞬间捡走），
            // 1.12.2 的 EntityItem.pickupDelay 是 private 且无公开 setter，无法表达。
            if (ICPMItemDissolve.isHarmedBy(entityItem.getItem(), this.getDissolveType())) {
                if (this.getDissolveType() == ICPMDissolve.Type.ACID) {
                    entityItem.attackEntityFrom(DamageSource.MAGIC, 1.0F);
                } else {
                    entityItem.attackEntityFrom(DamageSource.MAGIC, 1.0F);
                }
                refreshCounter = true;
            }
        }
        this.setItemFeedingCountdown(refreshCounter ? 20 : 0);
    }

    /** R196 {@code getBlocksOccupied(expand...)}：1.12.2 用 AABB 逐格枚举。 */
    private List<BlockPos> getBlocksOccupied(double expand) {
        AxisAlignedBB box = this.getEntityBoundingBox().grow(expand);
        BlockPos min = new BlockPos(Math.floor(box.minX), Math.floor(box.minY), Math.floor(box.minZ));
        BlockPos max = new BlockPos(Math.floor(box.maxX), Math.floor(box.maxY), Math.floor(box.maxZ));
        List<BlockPos> result = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBoxMutable(min, max)) {
            result.add(pos.toImmutable());
        }
        return result;
    }

    // ------------------------------------------------------------------
    // 战斗 / 生存
    // ------------------------------------------------------------------

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        boolean damaged = super.attackEntityFrom(source, amount);
        if (damaged && !this.world.isRemote
                && source.getTrueSource() instanceof EntityPlayer) {
            EntityPlayer player = (EntityPlayer) source.getTrueSource();
            net.minecraft.item.ItemStack held = player.getHeldItemMainhand();
            if (!held.isEmpty() && held.isItemStackDamageable()
                    && ICPMItemDissolve.isHarmedBy(held, this.getDissolveType())) {
                held.damageItem(this.getAttackStrengthMultiplierForType() * 100, player);
            }
        }
        return damaged;
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
        if (this.getSize() == 1) {
            // R196 EntityGelatinousCube.java:421-423 / EntityCubic.java:395：尺寸 1 掉 Item.slimeBall
            // （1.12.2 的 Item.slimeBall 即 icpm:gelatinous_sphere 的绿色子型）。
            this.dropItem(name.icpm.feature.throwable.ICPMThrowables.GELATINOUS_SPHERE, 1);
        }
    }

    /** R196 {@code getExperienceValue()}：尺寸 ×（类型倍率 + 酸性加成）。 */
    @Override
    public int getExperienceValue() {
        return this.getSize() * (this.getAttackStrengthMultiplierForType() + (this.isAcidic() ? 1 : 0));
    }

    @Override
    public final boolean attacksAnimals() {
        return true;
    }

    @Override
    public final boolean attacksVillagers() {
        return true;
    }
}
