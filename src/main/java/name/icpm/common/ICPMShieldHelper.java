package name.icpm.common;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/**
 * ICPM 装盾标记助手（Forge 1.20.1 适配）。
 *
 * <p>Fabric 端用 DataComponent {@code ICPM.SHIELD_ATTACHED} 标记"已装盾工具"；
 * 1.20.1 无 DataComponents，改用 ItemStack 的 NBT 布尔键 {@link #SHIELD_ATTACHED_TAG} 等价实现。
 *
 * <p>任何 ICPM 工具经 {@code icpm:shield_attach} 配方与 minecraft:shield 合成后获得此标记，
 * 右键即进入格挡态（见 {@code ShieldBlockItemForgeMixin}），受击伤害减半并对工具扣耐久
 * （见 {@code ShieldBlockHurtForgeMixin}）。
 */
public final class ICPMShieldHelper {

    /** 工具 ItemStack 上"已装盾"的 NBT 布尔键（替代 1.21 的 SHIELD_ATTACHED DataComponent）。 */
    public static final String SHIELD_ATTACHED_TAG = "ShieldAttached";

    private ICPMShieldHelper() {
    }

    /** 该物品是否处于"已装盾"状态。 */
    public static boolean hasShield(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        CompoundTag tag = stack.getTag();
        return tag != null && tag.getBoolean(SHIELD_ATTACHED_TAG);
    }

    /** 设置/清除"已装盾"标记（空栈忽略）。 */
    public static void setShield(ItemStack stack, boolean value) {
        if (stack.isEmpty()) {
            return;
        }
        stack.getOrCreateTag().putBoolean(SHIELD_ATTACHED_TAG, value);
    }
}
