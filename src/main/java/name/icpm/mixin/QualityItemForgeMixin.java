package name.icpm.mixin;

import name.icpm.common.EnumQuality;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/**
 * 物品品质支持（Forge 1.20.1，NBT 重设计替代 1.21 DataComponents）。
 *
 * 存储对齐 R196 判决源（ItemStack.java:171/217）：NBT tag "quality" = byte(ordinal)，
 * 无该键时默认 AVERAGE（R196 读逻辑）。1.6.4 本就用 NBT 存品质，此实现比 Fabric 的
 * DataComponents 更贴近 R196 原版行为。
 *
 * 提供获取/设置/循环品质的 duck 方法（供合成/右键品质切换等业务代码调用）。
 * tooltip 展示见 QualityTooltipForgeMixin（注入 Item.appendHoverText）。
 */
@Mixin(ItemStack.class)
public class QualityItemForgeMixin {

    /** 获取物品品质；无品质数据返回普通（AVERAGE），对齐 R196 读逻辑。 */
    @Unique
    public EnumQuality icpm$getQuality() {
        ItemStack stack = (ItemStack) (Object) this;
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("quality")) {
            return EnumQuality.Companion.fromOrdinal(tag.getByte("quality"));
        }
        return EnumQuality.AVERAGE;
    }

    /** 设置物品品质（R196：NBT "quality" 写 byte ordinal）。 */
    @Unique
    public void icpm$setQuality(EnumQuality quality) {
        ItemStack stack = (ItemStack) (Object) this;
        stack.getOrCreateTag().putByte("quality", (byte) quality.ordinal());
    }

    /** 品质等级（合成时间计算用）。 */
    @Unique
    public int icpm$getQualityLevel() {
        return icpm$getQuality().getQualityLevel();
    }

    /** 耐久度修正系数。 */
    @Unique
    public float icpm$getDurabilityModifier() {
        return icpm$getQuality().getDurabilityModifier();
    }

    /** 循环切换品质（工作台右键交互）；最高档回绕到最低（R196 品质循环）。 */
    @Unique
    public void icpm$cycleQuality() {
        EnumQuality current = icpm$getQuality();
        EnumQuality next = current.next();
        if (next == null) {
            next = EnumQuality.WRETCHED;
        }
        icpm$setQuality(next);
    }
}
