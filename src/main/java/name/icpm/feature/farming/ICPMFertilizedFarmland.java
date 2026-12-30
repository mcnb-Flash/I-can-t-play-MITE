package name.icpm.feature.farming;

import net.minecraft.block.BlockFarmland;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import java.util.HashSet;
import java.util.Set;

/**
 * R196「已施肥耕地」的 1.12.2 持久化。
 *
 * <p><b>R196 判决源</b>：{@code BlockFarmland.java:46}（metadata 说明「bit 8 set if fertilized」）、
 * {@code :213-226}（{@code isFertilized}/{@code setFertilized}）、
 * {@code ItemHoe.java:88-91}（翻耕时 {@code Math.random() < levelFraction} 施肥）、
 * {@code ItemHoe.java:108-115}（用锄头破坏成熟作物时同概率给下方耕地施肥）、
 * {@code BlockCrops.java:185-187}（施肥耕地 {@code ×1.5} 生长）、
 * {@code BlockCrops.java:124-126}（每次生长 1/256 概率消耗掉施肥状态）、
 * {@code BlockFarmland.java:116}（施肥耕地被踩不退化）。
 *
 * <p><b>为什么不能照抄 metadata</b>：R196 的 1.6.4 metadata 是 4 位，低 3 位存湿度（0~7）、
 * bit 8 存施肥；1.12.2 的 {@code BlockFarmland} 只暴露 {@code MOISTURE}(0~7) 一个属性，
 * 方块状态容器在构造时确定，Mixin 无法给原版方块追加属性，
 * 手动改 raw metadata 又会被 {@code getMetaFromState} 覆盖。
 * 故改用<b>按维度的坐标集合</b>持久化 —— 与 metadata 位语义等价（跟着坐标走、破坏即失效），
 * 且不污染原版方块状态。
 *
 * <p><b>自净</b>：查询时若该坐标已不是耕地（被挖掉 / 被踩平 / 换成别的方块），
 * 立即移除该条目并返回 false，因此集合不会无限增长。
 */
public final class ICPMFertilizedFarmland extends WorldSavedData {

    /** 存档键名。 */
    public static final String DATA_NAME = "icpm_fertilized_farmland";

    private final Set<Long> positions = new HashSet<Long>();

    public ICPMFertilizedFarmland() {
        super(DATA_NAME);
    }

    public ICPMFertilizedFarmland(String name) {
        super(name);
    }

    /** 取当前维度的实例（不存在则创建并挂到该维度的 per-world storage 上）。 */
    public static ICPMFertilizedFarmland get(World world) {
        WorldSavedData data = world.getPerWorldStorage().getOrLoadData(ICPMFertilizedFarmland.class, DATA_NAME);
        if (data instanceof ICPMFertilizedFarmland) {
            return (ICPMFertilizedFarmland) data;
        }
        ICPMFertilizedFarmland created = new ICPMFertilizedFarmland();
        world.getPerWorldStorage().setData(DATA_NAME, created);
        return created;
    }

    /**
     * R196 {@code BlockFarmland.isFertilized(metadata)}：该坐标的耕地是否已施肥。
     * 非耕地坐标一律 false，并顺手清掉过期条目。
     */
    public static boolean isFertilized(World world, BlockPos pos) {
        if (world == null || world.isRemote) {
            return false;
        }
        ICPMFertilizedFarmland data = get(world);
        long key = pos.toLong();
        if (!data.positions.contains(key)) {
            return false;
        }
        if (world.getBlockState(pos).getBlock() != Blocks.FARMLAND) {
            data.positions.remove(key);
            data.markDirty();
            return false;
        }
        return true;
    }

    /** R196 {@code BlockFarmland.setFertilized(world, x, y, z, true)}。 */
    public static void setFertilized(World world, BlockPos pos, boolean fertilized) {
        if (world == null || world.isRemote) {
            return;
        }
        ICPMFertilizedFarmland data = get(world);
        long key = pos.toLong();
        boolean changed = fertilized ? data.positions.add(key) : data.positions.remove(key);
        if (changed) {
            data.markDirty();
        }
    }

    /** 已施肥坐标数量（自检用）。 */
    public int size() {
        return this.positions.size();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        this.positions.clear();
        // 1.12.2 的 NBTTagCompound 没有 getLongArray（那是高版本才有的便捷方法），
        // 用 NBTTagList<TAG_Long> 存，tag type 4。
        NBTTagList list = nbt.getTagList("Farmland", 4);
        for (int i = 0; i < list.tagCount(); ++i) {
            this.positions.add(((NBTTagLong) list.get(i)).getLong());
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        NBTTagList list = new NBTTagList();
        for (Long value : this.positions) {
            list.appendTag(new NBTTagLong(value.longValue()));
        }
        compound.setTag("Farmland", list);
        return compound;
    }
}
