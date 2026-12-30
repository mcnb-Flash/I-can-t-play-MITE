package name.icpm.common;

/**
 * ICPM 合成时间计算公式工具类
 *
 * 规则（判决源 R196 EntityPlayerSP.calcUnmodifiedCraftingPeriod:513-521
 * + CraftingResult.getQualityAdjustedDifficulty:42-52）：
 * - 品质调整难度：<b>仅高于 average 的品质每级 ×2</b>；低于 average 不折减
 *   （R196 为 for(i &lt; quality_levels_above_average) 累乘，负数不执行 → 低品质不加速）；
 * - 基础时间：difficulty&lt;25 -&gt; 25 tick；&gt;100 -&gt; round((d-100)^0.8)+100；else round(d)；
 * - 最终时间 = max(基础时间 / (1 + 速度修正), 25)
 */
public final class CraftingTimeHelper {

    private CraftingTimeHelper() {
    }

    public static int calculateCraftingTime(EnumQuality quality, float baseDifficulty, float speedModifier) {
        int averageLevel = EnumQuality.AVERAGE.ordinal();
        int qualityLevel = quality.ordinal();
        // R196 CraftingResult.getQualityAdjustedDifficulty（:42-52）：仅高于 average 的品质每级 ×2，
        // 低于 average 不折减（此前用 pow(2, diff) 导致低品质合成反而加速，与 R196 相悖）。
        float qualityAdjustedDifficulty = baseDifficulty;
        for (int i = averageLevel; i < qualityLevel; ++i) {
            qualityAdjustedDifficulty *= 2.0f;
        }

        int baseTime;
        if (qualityAdjustedDifficulty < 25) {
            baseTime = 25;
        } else if (qualityAdjustedDifficulty > 100) {
            baseTime = (int) Math.round(Math.pow(qualityAdjustedDifficulty - 100, 0.8)) + 100;
        } else {
            baseTime = (int) Math.round(qualityAdjustedDifficulty);
        }

        return (int) Math.max(baseTime / (1.0f + speedModifier), 25.0f);
    }
}
