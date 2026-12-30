package name.icpm.common;

/**
 * ICPM 附魔经验值消耗辅助类（Forge 1.20.1 移植，纯 Java）。
 *
 * R196 Enchantment.getExperienceCost(enchantment_levels) = enchantment_levels * 100。
 * 附魔不检查 / 消耗【经验等级】，而是直接检查 / 消耗【经验值】。
 */
public final class ICPMEnchantmentHelper {
    public static final ICPMEnchantmentHelper INSTANCE = new ICPMEnchantmentHelper();
    private ICPMEnchantmentHelper() {}

    /** 附魔经验值消耗（R196: 附魔等级 × 100） */
    public int experienceCost(int enchantmentLevels) {
        return enchantmentLevels * 100;
    }
}
