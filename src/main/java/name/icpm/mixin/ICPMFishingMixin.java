package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;

import name.icpm.feature.fishing.ICPMFishingHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 钓鱼限制 · 抛竿条件（原 ASM HEAD_CANCEL_WITH_VALUE，改 mixin）。
 *
 * <p>钩子返回非 null（ActionResult.FAIL）= 取消抛竿并拒绝；返回 null = 放行原版（收线/正常抛竿）。
 */
@Mixin(ItemFishingRod.class)
public abstract class ICPMFishingMixin {

    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true)
    private void icpm$fishing(World world, EntityPlayer player, EnumHand hand, CallbackInfoReturnable<ActionResult<ItemStack>> cir) {
        ActionResult<ItemStack> result = ICPMFishingHooks.onItemRightClick((ItemFishingRod) (Object) this, world, player, hand);
        if (result != null) {
            cir.setReturnValue(result);
            cir.cancel();
        }
    }
}
