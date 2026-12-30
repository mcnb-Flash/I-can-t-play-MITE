package name.icpm.feature.livestock;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockBush;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraft.world.storage.MapStorage;

/**
 * R196 {@code BlockGrass.onTrampledBy}：动物走过草地会在草上留下"踩踏度"，
 * 踩得多了，地上的花草就有概率被踩掉（牛的效果翻倍）。
 *
 * <p>判决源：{@code BlockGrass.java:208-245}、{@code BlockPlant.java:84-90}。
 *
 * <pre>
 *   tramplings      0..15，每被踩一次 +1（满 15 封顶）
 *   effect          clamp((tramplings - 3) * 0.05, 0, 0.5)，牛 ×2
 *   触发条件        effect >= 0.2 且 Math.random() < effect * 2
 * </pre>
 *
 * <p>也就是说：踩 7 次以内什么都不会发生，踩到 10 次时上方花草每次有 70% 被踩掉。
 *
 * <p><b>平台取舍</b>：R196 把这 4 位塞进草方块的 metadata 高四位；1.12.2 的草方块
 * metadata 只剩 snowy 一位，没地方放，所以改存 {@link WorldSavedData}（按维度 + 坐标）。
 * 存盘点不是草方块时自动失效，避免坐标被别的方块占用后误判。
 */
public final class ICPMLivestockTrampling extends WorldSavedData {

    private static final String DATA_NAME = "icpm_livestock_trampling";
    private static final String TAG_TRAMPLINGS = "tramplings";

    /** R196 {@code BlockGrass.getTramplingBits()} = 15。 */
    private static final int MAX_TRAMPLINGS = 15;

    private final Map<Long, Integer> tramplings = new HashMap<Long, Integer>();

    public ICPMLivestockTrampling() {
        super(DATA_NAME);
    }

    public ICPMLivestockTrampling(String name) {
        super(name);
    }

    private static ICPMLivestockTrampling get(World world) {
        MapStorage storage = world.getPerWorldStorage();
        ICPMLivestockTrampling data = (ICPMLivestockTrampling) storage.getOrLoadData(
                ICPMLivestockTrampling.class, DATA_NAME);
        if (data == null) {
            data = new ICPMLivestockTrampling();
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        tramplings.clear();
        NBTTagList list = nbt.getTagList(TAG_TRAMPLINGS, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound entry = list.getCompoundTagAt(i);
            tramplings.put(entry.getLong("pos"), entry.getInteger("value"));
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (Map.Entry<Long, Integer> entry : tramplings.entrySet()) {
            NBTTagCompound item = new NBTTagCompound();
            item.setLong("pos", entry.getKey());
            item.setInteger("value", entry.getValue());
            list.appendTag(item);
        }
        nbt.setTag(TAG_TRAMPLINGS, list);
        return nbt;
    }

    /**
     * R196 {@code Block.onTrampledBy} 的动物分支。
     *
     * <p>只有草方块会累加踩踏度；其余方块（耕地、泥土、石头上方的花草等）
     * 在原文里要么是空实现，要么由落地冲击另行处理，这里同样不做。
     */
    public static void onTrampledBy(World world, BlockPos pos, EntityAnimal animal) {
        if (world.isRemote || !ICPMLivestock.isLivestock(animal)) {
            return;
        }
        IBlockState state = world.getBlockState(pos);
        if (state.getBlock() != Blocks.GRASS) {
            return;
        }
        ICPMLivestockTrampling data = get(world);
        int current = data.getTramplings(pos);
        if (current < MAX_TRAMPLINGS) {
            current++;
            data.tramplings.put(pos.toLong(), current);
            data.markDirty();
        }
        float effect = tramplingEffect(current);
        if (animal instanceof EntityCow) {
            effect *= 2.0F;
        }
        if (effect >= 0.2F && Math.random() < (double) (effect * 2.0F)) {
            trampleBlockAbove(world, pos.up(), animal);
        }
    }

    /** R196 {@code BlockPlant.onTrampledBy}：直接破坏；牛踩掉的不留掉落物。 */
    private static void trampleBlockAbove(World world, BlockPos pos, EntityAnimal animal) {
        if (!world.isBlockLoaded(pos)) {
            return;
        }
        Block block = world.getBlockState(pos).getBlock();
        if (!(block instanceof BlockBush)) {
            return;
        }
        boolean dropsAsSelf = !(animal instanceof EntityCow);
        world.destroyBlock(pos, dropsAsSelf);
    }

    private int getTramplings(BlockPos pos) {
        Integer value = tramplings.get(pos.toLong());
        return value == null ? 0 : value;
    }

    /** R196 {@code BlockGrass.getTramplingEffect}。 */
    public static float tramplingEffect(int tramplings) {
        return Math.min(Math.max((float) (tramplings - 3) * 0.05F, 0.0F), 0.5F);
    }
}
