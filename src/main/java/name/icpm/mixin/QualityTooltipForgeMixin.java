package name.icpm.mixin;

import name.icpm.common.EnumQuality;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * 物品品质 tooltip 展示（Forge 1.20.1）。
 *
 * 注入 Item.appendHoverText（1.20.1 签名：ItemStack, Level, List, TooltipFlag；
 * 1.21 为 TooltipDisplay/Consumer 版本），对带 NBT "quality" 的物品展示：
 * - 品质描述符（灰）——对齐 R196 ItemStack.getTooltip 灰色描述符；
 * - 耐久加成/惩罚（蓝/红）——对齐 R196 耐久修正展示。
 *
 * 1.20.1 无 DataComponents，品质直接读 NBT "quality"（QualityItemForgeMixin 同源逻辑）。
 */
@Mixin(Item.class)
public class QualityTooltipForgeMixin {

    @Inject(method = "appendHoverText", at = @At("TAIL"))
    private void icpm$appendQualityTooltip(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag, CallbackInfo ci) {
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains("quality")) {
            return;
        }
        EnumQuality q = EnumQuality.Companion.fromOrdinal(tag.getByte("quality"));

        // 品质描述符（灰）
        tooltip.add(Component.literal(q.getDescriptor()).withStyle(ChatFormatting.GRAY));

        // 耐久加成/惩罚
        float mod = q.getDurabilityModifier();
        if (mod < 1.0f) {
            tooltip.add(Component.literal("耐久 -" + (int) ((1.0f - mod) * 100.0f) + "%").withStyle(ChatFormatting.RED));
        } else if (mod > 1.0f) {
            tooltip.add(Component.literal("耐久 +" + (int) ((mod - 1.0f) * 100.0f) + "%").withStyle(ChatFormatting.BLUE));
        }
    }
}
