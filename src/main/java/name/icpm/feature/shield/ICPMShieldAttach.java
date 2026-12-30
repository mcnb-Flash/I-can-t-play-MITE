package name.icpm.feature.shield;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * 「装盾」标记的 NBT 存取（1.12.2 无 DataComponent，用 ItemStack NBT tag）。
 *
 * <p>对应 1.21.11 端的 {@code ICPM.SHIELD_ATTACHED}（Boolean data component）：
 * 工具在对应等级工作台与盾牌合成后获得该标记，持此工具右键可格挡，
 * 效果与 R196 相同（伤害减半 + 工具扣耐久）。
 *
 * <p>NBT 结构：{@code icpm:shield_attached = true}（boolean）。
 */
public final class ICPMShieldAttach {

    /** 装盾标记的 NBT 键（与 1.21.11 组件名 shield_attached 对齐）。 */
    public static final String TAG_KEY = "icpm:shield_attached";

    private ICPMShieldAttach() {
    }

    /** 该工具是否已装盾（带标记）。 */
    public static boolean has(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.getBoolean(TAG_KEY);
    }

    /** 给工具打上装盾标记（保留其余 NBT：附魔/耐久/自定义属性）。 */
    public static void mark(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setBoolean(TAG_KEY, true);
    }
}
