package name.icpm.feature.livestock;

import net.minecraft.block.BlockMushroom;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * R196 蘑菇的「成长阶段」的 1.12.2 持久化。
 *
 * <p><b>R196 判决源</b>：
 * <ul>
 *   <li>{@code BlockMushroom.java:30} —— 「Bits 1 and 2 used to track growth」，
 *       {@code getGrowthBits() = 3}，阶段范围 0~3；</li>
 *   <li>{@code BlockMushroom.java:169-201 tryGrowGiantMushroom} —— 每次成功施肥
 *       {@code incrementGrowth(metadata)}，<b>未到 3 就只涨阶段、不长大</b>；
 *       涨到 3 才 {@code setBlockToAir} 并生成巨型蘑菇；</li>
 *   <li>{@code BlockMushroom.java:203-235} —— {@code isMature} = 阶段等于 3。</li>
 * </ul>
 *
 * <p><b>为什么不照抄 metadata</b>：R196 把阶段塞进方块 metadata 的低两位；
 * 1.12.2 的 {@code BlockMushroom} 继承 {@code BlockBush}，state 里只有半砖式的
 * {@code BlockBush} 基础属性，没有 Growth 这类 {@code PropertyInteger}，
 * 而方块状态的属性表在构造时固定、Mixin 无法给原版方块追加属性。
 * 故按<b>维度 + 坐标</b>存阶段，语义等价（破坏即失效），且不污染原版方块状态。
 *
 * <p><b>自净</b>：查询时若该坐标已不是蘑菇方块（被挖掉 / 已长大成巨型蘑菇），
 * 立即移除条目，集合不会无限增长。
 */
public final class ICPMMushroomGrowth extends WorldSavedData {

    /** 存档键名。 */
    public static final String DATA_NAME = "icpm_mushroom_growth";

    /** R196 {@code BlockMushroom.getGrowthBits()} = 3，即成熟阶段。 */
    public static final int MAX_GROWTH = 3;

    private final Map<Long, Integer> stages = new HashMap<Long, Integer>();

    public ICPMMushroomGrowth() {
        super(DATA_NAME);
    }

    public ICPMMushroomGrowth(String name) {
        super(name);
    }

    public static ICPMMushroomGrowth get(World world) {
        WorldSavedData data = world.getPerWorldStorage().getOrLoadData(ICPMMushroomGrowth.class, DATA_NAME);
        if (data instanceof ICPMMushroomGrowth) {
            return (ICPMMushroomGrowth) data;
        }
        ICPMMushroomGrowth created = new ICPMMushroomGrowth();
        world.getPerWorldStorage().setData(DATA_NAME, created);
        return created;
    }

    /** 当前阶段（0~3）。坐标已不是蘑菇时清条目并返回 0。 */
    public static int getStage(World world, BlockPos pos) {
        if (world == null || world.isRemote) {
            return 0;
        }
        ICPMMushroomGrowth data = get(world);
        long key = pos.toLong();
        Integer stage = data.stages.get(key);
        if (stage == null) {
            return 0;
        }
        if (!(world.getBlockState(pos).getBlock() instanceof BlockMushroom)) {
            data.stages.remove(key);
            data.markDirty();
            return 0;
        }
        return stage.intValue();
    }

    /** R196 {@code isMature}：阶段已满 3。 */
    public static boolean isMature(World world, BlockPos pos) {
        return getStage(world, pos) >= MAX_GROWTH;
    }

    /**
     * R196 {@code BlockMushroom.incrementGrowth}：未满 3 时 +1，返回新阶段。
     * 只加阶段，不生成结构 —— 生成由调用方在阶段到达 3 时做。
     */
    public static int incrementGrowth(World world, BlockPos pos) {
        if (world == null || world.isRemote) {
            return 0;
        }
        int next = Math.min(getStage(world, pos) + 1, MAX_GROWTH);
        ICPMMushroomGrowth data = get(world);
        data.stages.put(pos.toLong(), Integer.valueOf(next));
        data.markDirty();
        return next;
    }

    /** 蘑菇被移除 / 被替换时清掉条目。 */
    public static void clear(World world, BlockPos pos) {
        if (world == null || world.isRemote) {
            return;
        }
        ICPMMushroomGrowth data = get(world);
        if (data.stages.remove(pos.toLong()) != null) {
            data.markDirty();
        }
    }

    /** 已记录坐标数量（自检用）。 */
    public int size() {
        return this.stages.size();
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        this.stages.clear();
        // 1.12.2 没有 getLongArray；用两条平行表：坐标列表 + 阶段字节数组。
        NBTTagList keys = nbt.getTagList("Pos", 4);
        byte[] values = nbt.getByteArray("Stage");
        for (int i = 0; i < keys.tagCount() && i < values.length; ++i) {
            this.stages.put(Long.valueOf(((NBTTagLong) keys.get(i)).getLong()),
                    Integer.valueOf(values[i] & 0xFF));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        NBTTagList keys = new NBTTagList();
        byte[] values = new byte[this.stages.size()];
        int i = 0;
        for (Iterator<Map.Entry<Long, Integer>> it = this.stages.entrySet().iterator(); it.hasNext(); ++i) {
            Map.Entry<Long, Integer> entry = it.next();
            keys.appendTag(new NBTTagLong(entry.getKey().longValue()));
            values[i] = (byte) entry.getValue().intValue();
        }
        compound.setTag("Pos", keys);
        compound.setByteArray("Stage", values);
        return compound;
    }
}
