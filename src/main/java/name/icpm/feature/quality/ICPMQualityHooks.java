package name.icpm.feature.quality;

import net.minecraft.item.ItemStack;

/**
 * 品质系统的 **ASM 注入钩子体**（1.12.2 无 mixin，注入逻辑放在静态方法里，由 transformer 调用）。
 *
 * 对应 1.20.1 端 {@code VanillaToolDurabilityForgeMixin.icpm$overrideVanillaToolDurability}
 * （注入 ItemStack.getMaxDamage() 的 RETURN 处，按 NBT 品质修正最大耐久）。
 */
public final class ICPMQualityHooks {

    private ICPMQualityHooks() {
    }

    /**
     * ItemStack.getMaxDamage() 返回前：按 NBT 品质修正最大耐久（R196 getMaxDamage(quality)）。
     *
     * 钩子签名（RETURN_MODIFY）：{@code (ItemStack 实例, 原返回值) -> 新返回值}
     */
    public static int onGetMaxDamage(ItemStack stack, int original) {
        if (original <= 0) {
            return original;
        }
        if (!ICPMQuality.hasQualityTag(stack)) {
            return original; // 无品质标记 → 不干预
        }
        int ordinal = ICPMQuality.getQualityOrdinal(stack);
        return ICPMQuality.applyQualityDurability(original, ordinal);
    }
}
