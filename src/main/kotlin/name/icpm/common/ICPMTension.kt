package name.icpm.common

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.Difficulty
import net.minecraft.world.level.Level
import net.minecraft.world.level.dimension.DimensionType
import kotlin.math.max
import kotlin.math.min

/**
 * ICPM 张力（Tension）难度体系（MITE 区域难度移植；Forge 1.20.1）。
 *
 * tension = clamp(居住时间/3,600,000, 0, 1) × (困难 ? 1.0 : 0.75) + 月相亮度因子 × 0.25；困难封顶 1.5。
 * 居住时间取自 chunk.inhabitedTime；月相因子取自 DimensionType.MOON_BRIGHTNESS_PER_PHASE。
 */
object ICPMTension {

    private const val INHABITED_FULL = 3_600_000L // 居住满值 tick（50 小时）

    /** 计算指定位置的全局张力（0 ~ 1.5）。非服务端 / 取不到区块返回 0。 */
    fun getTension(level: Level, pos: BlockPos): Float {
        val inhabited = getInhabitedTime(level, pos)
        val locality = clamp(inhabited.toFloat() / INHABITED_FULL.toFloat(), 0f, 1f)

        val diff = level.difficulty
        val diffMult = if (diff == Difficulty.HARD) 1.0f else 0.75f
        val moonFactor = getMoonPhaseFactor(level)

        var t = locality * diffMult + moonFactor * 0.25f
        // R196 World.getTensionFactorForBlock：difficulty<2 时整体 ×difficulty/2
        if (diff.id < 2) {
            t *= diff.id / 2.0f
        }
        if (diff == Difficulty.HARD) {
            t = min(t, 1.5f)
        }
        return max(t, 0.0f)
    }

    /** 便捷：直接用实体的世界与位置 */
    fun getTension(level: Level, entity: net.minecraft.world.entity.Entity): Float =
        getTension(level, entity.blockPosition())

    private fun getInhabitedTime(level: Level, pos: BlockPos): Long {
        if (level is ServerLevel) {
            return try {
                // 只读"已生成/在内存"的区块——禁止 getChunk（会同步 join 等区块生成，生成关键路径上会自锁）。
                val chunk = level.chunkSource.getChunkNow(pos.x shr 4, pos.z shr 4)
                chunk?.inhabitedTime ?: 0L
            } catch (ignored: Exception) {
                0L
            }
        }
        return 0L
    }

    private fun getMoonPhaseFactor(level: Level): Float {
        val phase = ICPMMoonPhase.phase(level.dayTime)
        val arr = DimensionType.MOON_BRIGHTNESS_PER_PHASE
        return if (phase >= 0 && phase < arr.size) arr[phase] else 1.0f
    }

    private fun clamp(v: Float, lo: Float, hi: Float): Float = max(lo, min(hi, v))
}
