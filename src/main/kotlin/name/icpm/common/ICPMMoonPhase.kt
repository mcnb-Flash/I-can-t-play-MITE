package name.icpm.common

import net.minecraft.world.level.Level
import net.minecraft.world.level.dimension.DimensionType

/**
 * ICPM 月相机制（R196 World.isBloodMoon/isBlueMoon/isHarvestMoon 移植；Forge 1.20.1）。
 *
 * 月相周期 8 天；血月每 32 天、蓝月每 128 天、丰收之月 = 血月后 8 天。
 */
object ICPMMoonPhase {

    /** 噩梦时代开关（服务端每 tick 由 ICPMWorldEvil 同步）。开启后每日 80% 概率为血月。 */
    private var nightmare = false

    /** 月相编号 0-7（0=满月，4=新月，R196 getMoonPhase） */
    fun phase(dayTime: Long): Int = ((dayTime / 24000L + 1L) % 8L).toInt()

    /** 服务端同步噩梦时代开关（ICPMWorldEvil.onServerTick 调用）。 */
    fun setNightmare(enabled: Boolean) {
        nightmare = enabled
    }

    fun isNightmare(): Boolean = nightmare

    /** 噩梦时代：确定性伪随机 80% 血月日（同一天恒定，跨天 / 重启不变）。 */
    private fun rollBloodDay(day: Long): Boolean = (day * 7L + 3L) % 10L < 8L

    /** 血月（R196：day/32 == 0 且非蓝月；噩梦时代：每日 80%）。 */
    fun isBloodMoon(dayTime: Long): Boolean {
        val day = dayTime / 24000L + 1L
        if (nightmare) return rollBloodDay(day)
        return day % 32L == 0L && !isBlueMoon(dayTime)
    }

    /** 蓝月（R196：day/128 == 0） */
    fun isBlueMoon(dayTime: Long): Boolean = (dayTime / 24000L + 1L) % 128L == 0L

    /** 丰收之月（R196：血月 + 8 天） */
    fun isHarvestMoon(dayTime: Long): Boolean = isBloodMoon(dayTime + 192000L)

    fun isBloodMoonDay(level: Level): Boolean = isBloodMoon(level.dayTime)
    fun isBlueMoonDay(level: Level): Boolean = isBlueMoon(level.dayTime)
    fun isHarvestMoonDay(level: Level): Boolean = isHarvestMoon(level.dayTime)

    /** 血月之夜：噩梦时代整夜恒为血月夜；否则按 R196（血月日 20:00 起至次日 6:00 前）。 */
    fun isBloodMoonNight(level: Level): Boolean = isBloodMoonNight(level.dayTime)

    fun isBloodMoonNight(dayTime: Long): Boolean {
        if (nightmare) return isBloodMoon(dayTime)
        val day = dayTime / 24000L + 1L
        val t = dayTime % 24000L
        val d = day % 32L
        val m = day % 128L
        // 血月日当晚 20:00（16000 tick）起
        if (d == 0L && m != 0L) return t >= 16000L
        // 血月次日凌晨（0:00 ~ 6:00 前）
        if (d == 1L && m != 1L) return t < 6000L
        return false
    }

    fun isBlueMoonNight(level: Level): Boolean = isNight(level) && isBlueMoonDay(level)
    fun isHarvestMoonNight(level: Level): Boolean = isNight(level) && isHarvestMoonDay(level)

    private fun isNight(level: Level): Boolean = level.dayTime % 24000L >= 13000L

    /**
     * MITE 定制月光亮度表（覆盖原版相位表），供 ServerLevel.getMoonBrightness 注入使用。
     * 血月 0.6 / 丰收月 1.0 / 蓝月 1.1 / 其余 月相因子×0.5+0.75（满月 1.25 / 新月 0.75）。
     */
    fun miteMoonBrightness(level: Level): Float {
        if (isBloodMoonDay(level)) return 0.6f
        if (isHarvestMoonDay(level)) return 1.0f
        if (isBlueMoonDay(level)) return 1.1f
        val p = phase(level.dayTime)
        val arr = DimensionType.MOON_BRIGHTNESS_PER_PHASE
        val factor = if (p >= 0 && p < arr.size) arr[p] else 1.0f
        return factor * 0.5f + 0.75f
    }
}
