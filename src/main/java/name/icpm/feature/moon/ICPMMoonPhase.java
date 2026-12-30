package name.icpm.feature.moon;

import net.minecraft.world.World;

/**
 * ICPM 月相机制（1.12.2 移植；忠实移植 1.20.1 端 {@code ICPMMoonPhase}，其算法源自 R196）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>{@code World.isBloodMoon(long, boolean)}（World.java:2073-2078）：
 *       {@code (unadjusted_tick / 24000L + 1L) % 32L == 0L && !isBlueMoon(...)} —— <b>每 32 天一次血月</b>；</li>
 *   <li>{@code World.isBlueMoon} —— {@code (day + 1) % 128 == 0}；</li>
 *   <li>{@code World.java:5711}：{@code is_blood_moon_night = is_blood_moon_24_hour_period && !is_blood_moon_day}
 *       —— <b>血月夜 = 血月日 && 夜晚</b>。</li>
 * </ul>
 *
 * <p>1.12.2 无「血月」原版概念，这里按 R196 的时间算法自行判定；
 * 1.12.2 的 {@code World.getTotalWorldTime()} 对应 R196 的 {@code getTotalWorldTime()}。
 */
public final class ICPMMoonPhase {

    private ICPMMoonPhase() {
    }

    /** R196 {@code World.getTimeOfSunrise()}（World.java:1489-1491） */
    public static final int TIME_OF_SUNRISE = 5000;

    /** R196 {@code World.getTimeOfSunset()}（World.java:1493-1495） */
    public static final int TIME_OF_SUNSET = 19000;

    /** R196 {@code WorldProvider.moonPhaseFactors}（WorldProvider.java:28） */
    private static final float[] MOON_PHASE_FACTORS = {
            1.0f, 0.75f, 0.5f, 0.25f, 0.0f, 0.25f, 0.5f, 0.75f
    };

    /** 相对天数（R196 口径：dayTime / 24000 + 1） */
    public static long dayOf(long dayTime) {
        return dayTime / 24000L + 1L;
    }

    /**
     * R196 {@code World.getAdjustedTimeOfDay()}（World.java:1505-1511）：
     * {@code (timeOfDay + 6000) % 24000}。0 点对应午夜。
     */
    public static int adjustedTimeOfDay(long dayTime) {
        return (int) ((dayTime + 6000L) % 24000L);
    }

    /**
     * 是否白天 —— <b>照 R196</b> {@code World.isDaytime()}（World.java:1526-1529）：
     * {@code adjusted_time_of_day > 5000 && < 19000}。
     *
     * <p>注意：这跟 1.12.2 原版 {@code World.isDaytime()}（{@code timeOfDay % 24000 < 12000}）
     * 不等价 —— R196 的白昼是 5:00~19:00，原版是 6:00~18:00。月相夜判定必须用本方法，
     * 否则血月夜 / 蓝月夜会各少算两小时。</p>
     */
    public static boolean isDaytime(long dayTime) {
        int t = adjustedTimeOfDay(dayTime);
        return t > TIME_OF_SUNRISE && t < TIME_OF_SUNSET;
    }

    /**
     * R196 {@code World.getMoonPhase()}（World.java:2039-2041 +
     * {@code WorldProvider.getMoonPhase} WorldProvider.java:126-128）：{@code (tick / 24000 + 1) % 8}。
     *
     * <p>1.12.2 原版是 {@code tick / 24000 % 8}，差 1，所以不能借用原版。</p>
     */
    public static int moonPhase(long dayTime) {
        return (int) (dayOf(dayTime) % 8L);
    }

    /** R196 {@code World.getCurrentMoonPhaseFactor()}（World.java:2043-2045） */
    public static float moonPhaseFactor(long dayTime) {
        return MOON_PHASE_FACTORS[moonPhase(dayTime) % 8];
    }

    /**
     * R196 {@code World.getMoonAscensionFactor()}（World.java:2064-2071）：
     * 月亮在天空中的「升程」，日出前 {@code 1 - t/5000} 递减到 0，日落后 {@code (t-19000)/5000} 递增到 1，
     * 白天恒 0。血月/丰收月/蓝月夜的染色强度全乘这个值。
     */
    public static float getMoonAscensionFactor(long dayTime) {
        int t = adjustedTimeOfDay(dayTime);
        if (t <= TIME_OF_SUNRISE) {
            return 1.0f - (float) t / (float) TIME_OF_SUNRISE;
        }
        if (t >= TIME_OF_SUNSET) {
            return (float) (t - TIME_OF_SUNSET) / (float) (24000 - TIME_OF_SUNSET);
        }
        return 0.0f;
    }

    /** 按世界时间取月亮升程；非主世界 R196 不做月光调制，返回 0 */
    public static float getMoonAscensionFactor(World world) {
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return 0.0f;
        }
        return getMoonAscensionFactor(world.getTotalWorldTime());
    }

    /**
     * R196 {@code World.getMoonBrightness(partial_tick, include_weather)}（World.java:2047-2054）。
     *
     * <p>血月 0.6 / 丰收月 1.0 / 蓝月 1.1 / 平常 {@code moonPhaseFactor * 0.5 + 0.75}；
     * 下雨时向 0.75 线性衰减（仅当亮度 > 0.75）。</p>
     */
    public static float getMoonBrightness(World world, float partialTicks, boolean includeWeather) {
        if (world == null) {
            return 0.0f;
        }
        long t = world.getTotalWorldTime();
        float brightness = isBloodMoon(world) ? 0.6f
                : (isHarvestMoon(world) ? 1.0f
                : (isBlueMoon(world) ? 1.1f
                : moonPhaseFactor(t) * 0.5f + 0.75f));
        if (includeWeather && brightness > 0.75f) {
            float rain = world.getRainStrength(partialTicks);
            if (rain > 0.0f) {
                brightness = brightness * (1.0f - rain) + 0.75f * rain;
            }
        }
        return brightness;
    }

    /**
     * 丰收月（R196 {@code World.isHarvestMoon}，World.java:2107-2112）：
     * 血月前 8 天（{@code +192000} tick），也就是每个月里血月前的那一夜月亮最亮。
     */
    public static boolean isHarvestMoon(long dayTime) {
        return isBloodMoon(dayTime + 192000L);
    }

    /** 丰收月（按世界时间，仅主世界） */
    public static boolean isHarvestMoon(World world) {
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return false;
        }
        return isHarvestMoon(world.getTotalWorldTime());
    }

    /** 丰收月夜（血月日 + 夜），R196 World.java:5713-5715 */
    public static boolean isHarvestMoonNight(World world) {
        return isHarvestMoon(world) && !isDaytime(world.getTotalWorldTime());
    }

    /**
     * 月狗夜（R196 {@code World.isMoonDog}，World.java:2118-2123）：
     * 蓝月前 8 天（{@code +192000}）。R196 只用它画蓝月晕，不做机制。
     */
    public static boolean isMoonDog(long dayTime) {
        return isBlueMoon(dayTime + 192000L);
    }

    /** 月狗夜（按世界时间，仅主世界） */
    public static boolean isMoonDog(World world) {
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return false;
        }
        return isMoonDog(world.getTotalWorldTime());
    }

    /** 蓝月（R196：day % 128 == 0） */
    public static boolean isBlueMoon(long dayTime) {
        return dayOf(dayTime) % 128L == 0L;
    }

    /** 血月（R196：day % 32 == 0 且非蓝月） */
    public static boolean isBloodMoon(long dayTime) {
        return dayOf(dayTime) % 32L == 0L && !isBlueMoon(dayTime);
    }

    /**
     * 满月（R196 {@code World.isFullMoon()} = {@code getMoonPhase() == 0}，
     * {@code World.java:2056-2058}）。
     *
     * <p>R196 的 {@code WorldProvider.getMoonPhase(t) = (t / 24000 + 1) % 8}（{@code WorldProvider.java:126-128}），
     * 1.12.2 原版是 {@code (t / 24000 % 8 + 8) % 8}，相差 1 —— 所以这里按 R196 公式自行计算，
     * 不借用 {@code World.getMoonPhase()}。</p>
     */
    public static boolean isFullMoon(long dayTime) {
        return dayOf(dayTime) % 8L == 0L;
    }

    /** 新月（R196 {@code World.isNewMoon()} = {@code getMoonPhase() == 4}，{@code World.java:2060-2062}） */
    public static boolean isNewMoon(long dayTime) {
        return dayOf(dayTime) % 8L == 4L;
    }

    /** 满月（按世界时间；R196 只在主世界有意义） */
    public static boolean isFullMoon(World world) {
        return world != null && world.provider != null && world.provider.getDimension() == 0
                && isFullMoon(world.getTotalWorldTime());
    }

    /** 新月（按世界时间；R196 只在主世界有意义） */
    public static boolean isNewMoon(World world) {
        return world != null && world.provider != null && world.provider.getDimension() == 0
                && isNewMoon(world.getTotalWorldTime());
    }

    /** 血月日（R196 isBloodMoon(false)：整个 24 小时期，不分昼夜） */
    public static boolean isBloodMoon(World world) {
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return false; // R196：仅主世界
        }
        return isBloodMoon(world.getTotalWorldTime());
    }

    /** 血月夜（R196 World.java:5711：血月日 && 非白天） */
    public static boolean isBloodMoonNight(long dayTime) {
        return isBloodMoon(dayTime) && !isDaytime(dayTime);
    }

    /** 蓝月日（R196 isBlueMoon(false)：{@code (day + 1) % 128 == 0}，仅主世界） */
    public static boolean isBlueMoon(World world) {
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return false; // R196：isBlueMoon 先判 isOverworld
        }
        return isBlueMoon(world.getTotalWorldTime());
    }

    /** 蓝月夜（R196 {@code isBlueMoon(true)}：蓝月日 && 非白天） */
    public static boolean isBlueMoonNight(World world) {
        return isBlueMoon(world) && !isDaytime(world.getTotalWorldTime());
    }

    /** 血月夜（按世界的总世界时间判定；非下界维度恒为 false，R196 isBloodMoon 仅主世界成立） */
    public static boolean isBloodMoonNight(World world) {
        if (world == null || world.provider == null || world.provider.getDimension() != 0) {
            return false; // R196：仅主世界有血月
        }
        return isBloodMoonNight(world.getTotalWorldTime());
    }
}
