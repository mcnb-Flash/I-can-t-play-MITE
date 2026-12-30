package name.icpm.feature.farming;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ICPM 植物病害状态管理器（R196 BlockCrops 疫病机制移植，1.12.2 端纯 Java）。
 *
 * <p>R196 把"染病(blighted)"存在作物 metadata 的第 8 位（bit 8）；1.12.2 的 BlockCrops
 * 用 AGE(0-7) 占满 metadata 低位，无空闲位可存 blight，故按 1.20.1 树口径改用<b>内存集合</b>
 * 追踪染病作物（与 R196 行为一致，仅存储手段不同，已记录口径）。
 *
 * <p>病害状态按 {@link World} 分桶存储（单机 mod 可接受）；方块被破坏/替换时清理，避免内存泄漏。
 * 由 1.20.1 端 {@code ICPMPlantDisease} 迁移而来，API 表面保持一致。
 */
public final class ICPMPlantDisease {

    public static final ICPMPlantDisease INSTANCE = new ICPMPlantDisease();

    /** 维度(World) -> 染病作物位置集合 */
    private final Map<World, Set<BlockPos>> DISEASED = new ConcurrentHashMap<>();

    private ICPMPlantDisease() {
    }

    public boolean isDiseased(World world, BlockPos pos) {
        Set<BlockPos> set = DISEASED.get(world);
        return set != null && set.contains(pos);
    }

    public void infect(World world, BlockPos pos) {
        DISEASED.computeIfAbsent(world, k -> ConcurrentHashMap.newKeySet()).add(pos);
    }

    public void cure(World world, BlockPos pos) {
        Set<BlockPos> set = DISEASED.get(world);
        if (set != null) {
            set.remove(pos);
        }
    }

    /** 方块被破坏 / 替换时清理，避免内存泄漏 */
    public void onBlockRemoved(World world, BlockPos pos) {
        Set<BlockPos> set = DISEASED.get(world);
        if (set != null) {
            set.remove(pos);
        }
    }

    /** 维度卸载时清理整桶数据 */
    public void clearWorld(World world) {
        DISEASED.remove(world);
    }
}
