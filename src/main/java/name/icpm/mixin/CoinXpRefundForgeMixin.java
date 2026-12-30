package name.icpm.mixin;

import name.icpm.recipe.CoinUncraftRecipe;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 金属币分解返还经验（Forge 1.20.1）。
 *
 * <p>{@link CoinUncraftRecipe#assemble} 给分解产物（金属粒）在 NBT 键
 * {@link CoinUncraftRecipe#COIN_XP_TAG} 写入应返还经验（1.20.1 无 DataComponents，改用 NBT）。
 * 玩家从结果槽取走时（{@code ResultSlot.onTake}）读取经验值返还，并移除该键。
 */
@Mixin(ResultSlot.class)
public abstract class CoinXpRefundForgeMixin {

    @Inject(method = "onTake", at = @At("HEAD"))
    private void icpm$refundCoinXp(Player player, ItemStack stack, CallbackInfo ci) {
        if (stack == null || stack.isEmpty() || player.level().isClientSide()) {
            return;
        }
        if (!stack.hasTag()) {
            return;
        }
        net.minecraft.nbt.CompoundTag tag = stack.getTag();
        if (tag == null) {
            return;
        }
        int xp = tag.getInt(CoinUncraftRecipe.COIN_XP_TAG);
        if (xp > 0) {
            player.giveExperiencePoints(xp);
            stack.removeTagKey(CoinUncraftRecipe.COIN_XP_TAG);
        }
    }
}
