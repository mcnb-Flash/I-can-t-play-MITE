package name.icpm.mixin;

import name.icpm.entity.projectile.ICPMWebEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 网缠身禁合成（判决源实锤）：
 * - {@code EntityPlayer.isUpperBodyInWeb()}（EntityPlayer.java:2762-2764）：
 *   包围盒从 脚+1.0 到顶部 范围内有蜘蛛网材质；
 * - {@code SlotCrafting.canPlayerCraftItem:186}：{@code if (player.isUpperBodyInWeb()) return false;}
 *   —— 上半身被蜘蛛网缠住时<b>无法取出合成产物</b>（GUI 同时提示 "crafting.prevented"）。
 *
 * <p>1.21 映射：{@code ResultSlot}（合成/烧炼产物槽）未覆写 {@code mayPickup}，
 * 故注入其基类 {@link Slot} 的 {@code mayPickup}，仅当槽是 {@code ResultSlot}
 * 且玩家上半身被网缠住时拒绝取出（{@code tryRemove} 会因此返回空，shift 与单击取出均被拦）。
 */
@Mixin(Slot.class)
public abstract class WebBlockedCraftingMixin {

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void icpm$noCraftResultWhileWebbed(Player player, CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this instanceof ResultSlot && ICPMWebEntity.isUpperBodyInWeb(player)) {
            cir.setReturnValue(false);
        }
    }
}
