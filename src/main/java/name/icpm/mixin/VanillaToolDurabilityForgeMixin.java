package name.icpm.mixin;

import name.icpm.common.EnumQuality;
import name.icpm.item.ICPMToolProperties;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 原版工具 ICPM 耐久覆盖（Forge 1.20.1）。
 * 将 ICPM 注册工具（铜、铁、金、钻石等系）的最大耐久度替换为 ICPM 公式计算值，
 * 再应用品质系数。
 *
 * ICPM 公式：4 × 部件数 × 材质耐久系数 × 100（平均品质）
 * - 铜镐 = 4800（普通品质）、铁镐 = 9600、钻石镐 = 19200。
 *
 * 品质系数读 NBT "quality"（QualityItemForgeMixin 同源；1.20.1 无 DataComponents）。
 */
@Mixin(value = ItemStack.class, priority = 900)
public class VanillaToolDurabilityForgeMixin {

    @Inject(method = "getMaxDamage", at = @At("RETURN"), cancellable = true)
    private void icpm$overrideVanillaToolDurability(CallbackInfoReturnable<Integer> cir) {
        ItemStack stack = (ItemStack) (Object) this;
        int originalMaxDamage = cir.getReturnValue();

        // 只对可损坏物品生效
        if (originalMaxDamage <= 0) {
            return;
        }

        // 检查是否是 ICPM 注册工具
        if (!ICPMToolProperties.isICPMTool(stack)) {
            return;
        }

        // ICPM 计算的基础耐久值
        int miteDurability = ICPMToolProperties.getMaxDurability(stack);
        if (miteDurability <= 0) {
            return;
        }

        // 应用品质系数（NBT "quality"，无则平均 1.0 不变）
        CompoundTag tag = stack.getTag();
        if (tag != null && tag.contains("quality")) {
            EnumQuality quality = EnumQuality.Companion.fromOrdinal(tag.getByte("quality"));
            miteDurability = (int) (miteDurability * quality.getDurabilityModifier());
        }

        cir.setReturnValue(miteDurability);
    }
}
