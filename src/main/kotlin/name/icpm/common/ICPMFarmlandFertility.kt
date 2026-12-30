package name.icpm.common

import net.minecraft.core.BlockPos
import net.minecraft.resources.ResourceKey
import net.minecraft.world.level.Level
import java.util.HashMap
import java.util.concurrent.ConcurrentHashMap

/**
 * ICPM 耕地肥力管理器（R196 BlockFarmland 的 bit 8 fertilized 移植）。
 *
 * R196 判决源：
 *  - BlockFarmland.java:46 —— bit 8 set if fertilized（肥力是单比特：已施肥 / 未施肥）
 *  - BlockCrops.java:185-187 —— 已施肥时 var5 *= 1.5f（生长速率 ×1.5）
 *  - BlockCrops.java:124-125 —— 生长成功时 rand.nextInt(256) == 0（1/256）取消施肥
 *  - BlockFarmland.java:239-252 —— 只有未施肥的耕地才能被粪便施肥
 *
 * 1.20.1 的耕地没有空闲 bit，故用内存态集合保存"已施肥"的耕地位置（按维度分桶，维度卸载清理）。
 */
object ICPMFarmlandFertility {

    /** R196 是单比特：只有"已施肥 / 未施肥"两种状态。 */
    const val MAX_FERTILITY = 1

    private val FERTILITY: MutableMap<ResourceKey<Level>, MutableMap<BlockPos, Int>> = ConcurrentHashMap()

    fun get(dim: ResourceKey<Level>, pos: BlockPos): Int {
        val map = FERTILITY[dim] ?: return 0
        return map.getOrDefault(pos, 0)
    }

    /** 是否已施肥（R196 BlockFarmland.isFertilized）。 */
    fun isFertilized(dim: ResourceKey<Level>, pos: BlockPos): Boolean = get(dim, pos) > 0

    /** 施肥（R196 BlockFarmland.setFertilized(world,x,y,z,true)）。 */
    fun add(dim: ResourceKey<Level>, pos: BlockPos, amount: Int): Int {
        if (amount <= 0) return get(dim, pos)
        val map = FERTILITY.computeIfAbsent(dim) { HashMap() }
        map[pos.immutable()] = MAX_FERTILITY
        return MAX_FERTILITY
    }

    /** 取消施肥（R196 setFertilized(..., false)）。返回取消前的状态（1 = 本次确实取消了施肥）。 */
    fun consume(dim: ResourceKey<Level>, pos: BlockPos): Int {
        val map = FERTILITY[dim] ?: return 0
        val current = map.getOrDefault(pos, 0)
        if (current <= 0) return 0
        map.remove(pos)
        return current
    }

    /** 耕地被破坏/替换时清除 */
    fun onBlockRemoved(dim: ResourceKey<Level>, pos: BlockPos) {
        FERTILITY[dim]?.remove(pos)
    }

    /** 维度卸载时清理 */
    fun clearDimension(dim: ResourceKey<Level>) {
        FERTILITY.remove(dim)
    }
}
