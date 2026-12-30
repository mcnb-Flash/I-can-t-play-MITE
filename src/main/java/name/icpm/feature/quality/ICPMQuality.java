package name.icpm.feature.quality;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

/**
 * ICPM 物品品质（R196 机制，1.12.2 移植）。
 *
 * 1.6.4（MITE/R196）时代没有 DataComponents，品质以 NBT 存在物品实例上，
 * 键名与字节语义与 1.20.1 端一致（NBT 键 "quality" = 档位 ordinal 的 byte）。
 *
 * 品质档位与耐久系数（R196 EnumQuality 同源，1.20.1 端 EnumQuality.kt 直接对照）：
 *   wretched 0.5x / poor 0.75x / average 1.0x（默认）/ fine 1.5x / excellent 2.0x /
 *   superb 2.5x / masterwork 3.0x / legendary 3.5x
 *
 * 耐久换算（R196 Item.getMaxDamage(quality)）：{@code max(round(maxDamage * modifier), 1)}。
 */
public final class ICPMQuality {

    /** NBT 键名（与 1.20.1 端一致，便于存档互通与对照排查） */
    public static final String NBT_KEY = "quality";

    /** R196 序列化用小写名 */
    private static final String[] SERIAL_NAMES = {
            "wretched", "poor", "average", "fine", "excellent", "superb", "masterwork", "legendary"
    };

    /** 中文描述符（tooltip 展示） */
    private static final String[] DESCRIPTORS = {
            "粗糙", "劣质", "普通", "精良", "优秀", "卓越", "大师", "传说"
    };

    /** 耐久度修正系数 */
    private static final float[] MODIFIERS = {0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 2.5f, 3.0f, 3.5f};

    /** 默认档位 = average（ordinal 2） */
    public static final int AVERAGE = 2;

    private ICPMQuality() {
    }

    /** 读取品质档位 ordinal（无 NBT / 非法值 → average） */
    public static int getQualityOrdinal(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return AVERAGE;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null || !tag.hasKey(NBT_KEY)) {
            return AVERAGE;
        }
        int ord = tag.getByte(NBT_KEY) & 0xFF;
        return (ord >= 0 && ord < MODIFIERS.length) ? ord : AVERAGE;
    }

    /** 是否携带明确的品质标记（用于 tooltip 只在有标记时显示） */
    public static boolean hasQualityTag(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        NBTTagCompound tag = stack.getTagCompound();
        return tag != null && tag.hasKey(NBT_KEY);
    }

    /** 写入品质档位 */
    public static void setQualityOrdinal(ItemStack stack, int ordinal) {
        if (stack == null || ordinal < 0 || ordinal >= MODIFIERS.length) {
            return;
        }
        NBTTagCompound tag = stack.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            stack.setTagCompound(tag);
        }
        tag.setByte(NBT_KEY, (byte) ordinal);
    }

    /** 耐久度修正系数 */
    public static float getDurabilityModifier(int ordinal) {
        if (ordinal < 0 || ordinal >= MODIFIERS.length) {
            return MODIFIERS[AVERAGE];
        }
        return MODIFIERS[ordinal];
    }

    /** 中文描述符 */
    public static String getDescriptor(int ordinal) {
        if (ordinal < 0 || ordinal >= DESCRIPTORS.length) {
            return DESCRIPTORS[AVERAGE];
        }
        return DESCRIPTORS[ordinal];
    }

    /** R196 序列化用小写名 */
    public static String getSerialName(int ordinal) {
        if (ordinal < 0 || ordinal >= SERIAL_NAMES.length) {
            return SERIAL_NAMES[AVERAGE];
        }
        return SERIAL_NAMES[ordinal];
    }

    /** 档位总数 */
    public static int count() {
        return MODIFIERS.length;
    }

    /**
     * R196 耐久换算：{@code max(round(maxDamage * modifier), 1)}。
     * average（1.0x）时返回原值。
     */
    public static int applyQualityDurability(int maxDamage, int ordinal) {
        if (maxDamage <= 0) {
            return maxDamage;
        }
        float modifier = getDurabilityModifier(ordinal);
        if (modifier == 1.0f) {
            return maxDamage;
        }
        int scaled = (int) Math.round(maxDamage * modifier);
        return Math.max(1, scaled);
    }
}
