package name.icpm.common;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ICPM 植物病害管理器（1.6.4 作物病害机制移植；Forge 1.20.1，纯 Java）。
 *
 * <p>作物随机刻中有概率患病：患病停止生长、骨粉可治疗。病害状态仅存于服务端内存
 * （单机 mod 可接受），按维度分桶存储，维度卸载时清理。由 Kotlin 版本迁移而来，API 表面保持一致。
 */
public final class ICPMPlantDisease {

    public static final ICPMPlantDisease INSTANCE = new ICPMPlantDisease();

    /** 维度 -> 患病作物位置集合 */
    private final Map<ResourceKey<Level>, Set<BlockPos>> DISEASED = new ConcurrentHashMap<>();

    private ICPMPlantDisease() {
    }

    public boolean isDiseased(ResourceKey<Level> dim, BlockPos pos) {
        Set<BlockPos> set = DISEASED.get(dim);
        return set != null && set.contains(pos);
    }

    public void infect(ResourceKey<Level> dim, BlockPos pos) {
        DISEASED.computeIfAbsent(dim, k -> ConcurrentHashMap.newKeySet()).add(pos.immutable());
    }

    public void cure(ResourceKey<Level> dim, BlockPos pos) {
        Set<BlockPos> set = DISEASED.get(dim);
        if (set != null) {
            set.remove(pos);
        }
    }

    /** 方块被破坏 / 替换时清理，避免内存泄漏 */
    public void onBlockRemoved(ResourceKey<Level> dim, BlockPos pos) {
        Set<BlockPos> set = DISEASED.get(dim);
        if (set != null) {
            set.remove(pos);
        }
    }

    /** 维度卸载时清理整桶数据 */
    public void clearDimension(ResourceKey<Level> dim) {
        DISEASED.remove(dim);
    }
}
