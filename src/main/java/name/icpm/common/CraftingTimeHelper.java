package name.icpm.common;

/**
 * ICPM 合成时间计算公式工具类（Forge 1.20.1 移植，纯 Java）。
 *
 * 判决源 R196 EntityPlayerSP.calcUnmodifiedCraftingPeriod:513-521 + CraftingResult.getQualityAdjustedDifficulty:42-52：
 *  - 品质调整难度：仅高于 average 的品质每级 ×2；低于 average 不折减（R196 负数不执行 → 低品质不加速）；
 *  - 基础时间：difficulty<25 → 25 tick；>100 → round((d-100)^0.8)+100；else round(d)；
 *  - 最终时间 = max(基础时间 / (1 + 速度修正), 25)。
 */
public final class CraftingTimeHelper {
    public static final CraftingTimeHelper INSTANCE = new CraftingTimeHelper();
    private CraftingTimeHelper() {}

    public int calculateCraftingTime(EnumQuality quality, float baseDifficulty, float speedModifier) {
        int averageLevel = EnumQuality.AVERAGE.ordinal();
        int qualityLevel = quality.ordinal();
        // 仅高于 average 的品质每级 ×2，低于 average 不折减
        float qualityAdjustedDifficulty = baseDifficulty;
        for (int i = averageLevel; i < qualityLevel; i++) {
            qualityAdjustedDifficulty *= 2.0f;
        }

        int baseTime;
        if (qualityAdjustedDifficulty < 25) {
            baseTime = 25;
        } else if (qualityAdjustedDifficulty > 100) {
            baseTime = (int) Math.round(Math.pow(qualityAdjustedDifficulty - 100, 0.8)) + 100;
        } else {
            baseTime = Math.round(qualityAdjustedDifficulty);
        }

        return (int) Math.max(baseTime / (1.0f + speedModifier), 25.0f);
    }
}
