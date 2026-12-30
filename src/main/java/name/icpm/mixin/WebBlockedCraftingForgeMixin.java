package name.icpm.mixin;

import name.icpm.common.ICPMWebHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 网缠身禁合成（判决源实锤）：
 * - {@code EntityPlayer.isUpperBodyInWeb()}（EntityPlayer.java:2762-2764）：包围盒从脚+1.0 到顶部范围内有蜘蛛网。
 * - {@code SlotCrafting.canPlayerCraftItem:186}：{@code if (player.isUpperBodyInWeb()) return false;}
 *   上半身被蜘蛛网缠住时<b>无法取出合成产物</b>。
 *
 * <p>1.20.1 映射：{@code ResultSlot} 未覆写 {@code mayPickup}，故注入其基类 {@link Slot#mayPickup(Player)}，
 * 仅当槽是 {@link ResultSlot} 且玩家上半身被网缠住时拒绝取出（单击与 shift 取物均被拦）。
 */
@Mixin(Slot.class)
public abstract class WebBlockedCraftingForgeMixin {

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void icpm$noCraftResultWhileWebbed(Player player, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ResultSlot && ICPMWebHelper.isUpperBodyInWeb(player)) {
            cir.setReturnValue(false);
        }
    }
}
