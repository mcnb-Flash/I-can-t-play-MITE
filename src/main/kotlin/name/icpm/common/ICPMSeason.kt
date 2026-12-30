package name.icpm.common

import net.minecraft.world.level.Level

/**
 * ICPM 季节系统（Forge 1.20.1 移植）。
 *
 * 周期与 R196 月相对齐：一年 = 128 天（蓝月周期），一季 = 32 天（血月周期），四季 = 春/夏/秋/冬。
 * 效果：春 生长小幅加速 / 夏 无加成 / 秋 大幅加速 / 冬 几乎停止。
 */
object ICPMSeason {

    /** 一季天数 = 32（与血月周期一致） */
    const val DAYS_PER_SEASON = 32L

    /** 一年天数 = 128（与蓝月周期一致） */
    const val DAYS_PER_YEAR = 128L

    enum class Season { SPRING, SUMMER, AUTUMN, WINTER }

    /** 当前季节（按游戏日计算：day = dayTime/24000 + 1） */
    fun getSeason(dayTime: Long): Season {
        val day = dayTime / 24000L + 1L
        val index = (((day - 1L) / DAYS_PER_SEASON) % 4L).toInt()
        return when (index) {
            0 -> Season.SPRING
            1 -> Season.SUMMER
            2 -> Season.AUTUMN
            else -> Season.WINTER
        }
    }

    fun getSeason(level: Level): Season = getSeason(level.dayTime)

    fun isSpring(dayTime: Long): Boolean = getSeason(dayTime) == Season.SPRING
    fun isSummer(dayTime: Long): Boolean = getSeason(dayTime) == Season.SUMMER
    fun isAutumn(dayTime: Long): Boolean = getSeason(dayTime) == Season.AUTUMN
    fun isWinter(dayTime: Long): Boolean = getSeason(dayTime) == Season.WINTER

    /** 季节语言键（message.icpm.season.spring 等） */
    fun messageKey(season: Season): String = "message.icpm.season." + season.name.lowercase()

    /** 季节对作物生长的速度加成（叠加到 getGrowthSpeed） */
    fun growthBonus(season: Season): Float = when (season) {
        Season.SPRING -> 1.0f   // 春雨滋润
        Season.SUMMER -> 0.0f   // 炎热干燥
        Season.AUTUMN -> 2.0f   // 丰收季节
        Season.WINTER -> -2.0f  // 严寒，几乎不生长
    }
}
