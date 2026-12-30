package name.icpm.mixin;

import name.icpm.common.ICPMEnchantEffects;
import name.icpm.common.ICPMFarmlandFertility;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 肥沃附魔（R196 {@code EnchantmentFertility} 移植，Forge 1.20.1）。
 *
 * <p>R196 判决源 {@code ItemHoe.java:88-91}（{@code ItemMattock} / {@code ItemScythe} 同款）：
 * 锄地成耕后，以 {@code EnchantmentHelper.getEnchantmentLevelFraction(Enchantment.fertility, item_stack)}
 * 的概率把耕地直接设为已施肥。其中 {@code getEnchantmentLevelFraction = level / getNumLevels()}，
 * fertility 的 {@code numLevels = 5} ⇒ <b>概率 = 附魔等级 / 5</b>。
 */
@Mixin(HoeItem.class)
public abstract class ICPMFertilityForgeMixin {

    @Inject(method = "useOn", at = @At("TAIL"))
    private void icpm$fertility(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (!cir.getReturnValue().consumesAction() || context.getLevel().isClientSide()) {
            return;
        }
        Level level = context.getLevel();
        ItemStack hoe = context.getItemInHand();
        int lvl = ICPMEnchantEffects.INSTANCE.level(level, hoe, "fertility");
        if (lvl <= 0) {
            return;
        }
        // R196：概率 = 附魔等级 / 5，命中则把刚翻好的耕地直接设为已施肥
        if (level.random.nextFloat() < (float) lvl / 5.0f) {
            ICPMFarmlandFertility.INSTANCE.add(level.dimension(), context.getClickedPos(), 1);
        }
    }
}
