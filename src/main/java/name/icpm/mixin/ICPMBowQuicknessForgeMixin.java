package name.icpm.mixin;

import name.icpm.common.ICPMEnchantEffects;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 迅捷附魔（R196 EnchantmentQuickness 移植）：弓拉弓时间每级 -2 tick（最少 5 tick）。
 *
 * <p>Forge 1.20.1 的 {@code BowItem.getUseDuration} 仅含 {@code ItemStack} 一参（无 Level/LivingEntity），
 * 故附魔等级查询走新增的、无需 Level 上下文的 {@code ICPMEnchantEffects.level(ItemStack, String)} overload。
 */
@Mixin(BowItem.class)
public abstract class ICPMBowQuicknessForgeMixin {

    @Inject(method = "getUseDuration", at = @At("RETURN"), cancellable = true, require = 1)
    private void icpm$quickness(ItemStack itemStack, CallbackInfoReturnable<Integer> cir) {
        int lvl = ICPMEnchantEffects.INSTANCE.level(itemStack, "quickness");
        if (lvl > 0) {
            cir.setReturnValue(Math.max(5, cir.getReturnValue() - lvl * 2));
        }
    }
}
