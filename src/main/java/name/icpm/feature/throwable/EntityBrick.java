package name.icpm.feature.throwable;

import net.minecraft.block.Block;
import net.minecraft.block.BlockPane;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * R196 {@code EntityBrick}（1.12.2 移植，{@code EntityBrick.java:17-65}）。
 *
 * <p>逐条对照：
 * <ul>
 *   <li>重力 {@code getGravityVelocity() = 0.07f}；</li>
 *   <li>命中实体：{@code causeThrownDamage(this, getThrower())} 2.0 点伤害；</li>
 *   <li>命中方块（服务端）：若为玻璃板（R196 {@code Block.thinGlass}）则
 *       {@code destroyBlock(info, true)}（掉落且带破坏音效）；否则调用方块自己的
 *       {@code onEntityCollidedWithBlock} → 1.12.2 {@code Block.onEntityCollision}；</li>
 *   <li>喷 8 个砖粉粒子（下界砖版为 {@code brickpoof_netherrack}）；</li>
 *   <li>服务端 {@code setDead()}。</li>
 * </ul>
 *
 * <p><b>平台近似</b>：R196 的 {@code EnumParticle.brickpoof / brickpoof_netherrack} 是自有粒子，
 * 1.12.2 不可注册新枚举；本端用 8 个 {@code ITEM_CRACK}（对应砖 / 下界砖物品图标）近似，
 * 服务端经 {@code WorldServer.spawnParticle} 广播给周围客户端。
 *
 * <p><b>物品种类同步</b>：R196 的 {@code private Item item} 不入 NBT 也不走网络包；
 * 1.12.2 需要客户端渲染器知道用哪张图标，故用 {@link EntityDataManager} 同步 0/1（砖 / 下界砖），
 * 并在 NBT 里持久化。
 */
public class EntityBrick extends EntityThrowable {

    private static final DataParameter<Byte> ITEM_KIND =
            EntityDataManager.createKey(EntityBrick.class, DataSerializers.BYTE);

    public EntityBrick(World worldIn) {
        super(worldIn);
    }

    public EntityBrick(World worldIn, Item item) {
        super(worldIn);
        this.setItem(item);
    }

    public EntityBrick(World worldIn, EntityLivingBase thrower, Item item) {
        super(worldIn);
        this.thrower = thrower;
        this.setItem(item);
        ICPMThrowableHelper.throwFrom(this, thrower, 1.2F);
    }

    public EntityBrick(World worldIn, double x, double y, double z, Item item) {
        super(worldIn, x, y, z);
        this.setItem(item);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(ITEM_KIND, (byte) 0);
    }

    private void setItem(Item item) {
        this.dataManager.set(ITEM_KIND, (byte) (item == ICPMThrowables.NETHER_BRICK ? 1 : 0));
    }

    /** R196 {@code getModelItem()}：渲染与粒子都按它取图标。 */
    public Item getModelItem() {
        return this.dataManager.get(ITEM_KIND) == 1 ? ICPMThrowables.NETHER_BRICK : ICPMThrowables.BRICK;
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
        if (result.entityHit != null && !this.world.isRemote) {
            result.entityHit.attackEntityFrom(
                    DamageSource.causeThrownDamage(this, this.getThrower()), 2.0F);
        }
        if (!this.world.isRemote && result.typeOfHit == RayTraceResult.Type.BLOCK) {
            BlockPos pos = result.getBlockPos();
            IBlockState state = this.world.getBlockState(pos);
            Block block = state.getBlock();
            if (isThinGlass(block, state)) {
                this.world.destroyBlock(pos, true);
            } else {
                block.onEntityCollision(this.world, pos, state, this);
            }
        }
        this.spawnPoofParticles();
        if (!this.world.isRemote) {
            this.setDead();
        }
    }

    /** R196 {@code Block.thinGlass}：1.12.2 对应所有玻璃板（含染色玻璃板，材质同为 GLASS）。 */
    private static boolean isThinGlass(Block block, IBlockState state) {
        return block == Blocks.GLASS_PANE
                || (block instanceof BlockPane && state.getMaterial() == Material.GLASS);
    }

    /**
     * R196 的 {@code brickpoof} 粒子：1.12.2 用砖物品的 {@code ITEM_CRACK} 粒子近似，
     * 经 {@code WorldServer.spawnParticle} 广播给周围客户端（服务端 {@code World.spawnParticle}
     * 是空实现，不广播则玩家看不到）。
     */
    private void spawnPoofParticles() {
        if (!this.world.isRemote && this.world instanceof WorldServer) {
            int itemId = Item.getIdFromItem(this.getModelItem());
            ((WorldServer) this.world).spawnParticle(EnumParticleTypes.ITEM_CRACK,
                    this.posX, this.posY, this.posZ, 8, 0.0D, 0.0D, 0.0D, 0.0D, itemId, 0);
        }
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setByte("BrickKind", this.dataManager.get(ITEM_KIND));
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        if (compound.hasKey("BrickKind", 99)) {
            this.dataManager.set(ITEM_KIND, compound.getByte("BrickKind"));
        }
    }
}
