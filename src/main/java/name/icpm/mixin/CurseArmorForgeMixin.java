package name.icpm.mixin;

import name.icpm.curse.ICPMCurse;
import name.icpm.curse.ICPMCurseManager;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 诅咒：无法穿戴盔甲 —— R196 SlotArmor/ItemArmor.onArmorEquip 语义移植。
 * 1.20.1 里没有独立的 ArmorSlot 类：护甲槽是 InventoryMenu 的匿名内部类
 * net.minecraft.world.inventory.InventoryMenu$1（javap 实锤），故用 targets 字符串定位。
 * realize 瞬间自动脱甲的 dropAllArmor 在 ICPMCurseManager.applyRealized 内完成。
 * 1.20.1 构造签名（含合成的 this$0）：
 * (InventoryMenu, Container, int, int, int, Player, EquipmentSlot)，最后一位是 EquipmentSlot。
 */
@Mixin(targets = "net.minecraft.world.inventory.InventoryMenu$1")
public abstract class CurseArmorForgeMixin {

    @Unique
    private LivingEntity icpm$slotOwner;

    @Inject(method = "<init>", at = @At("TAIL"))
    private void icpm$captureOwner(InventoryMenu menu, Container container, int slotIndex,
                                   int x, int y, Player owner, EquipmentSlot slot, CallbackInfo ci) {
        this.icpm$slotOwner = owner;
    }

    @Inject(method = "mayPlace", at = @At("RETURN"), cancellable = true)
    private void icpm$blockArmor(ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        if (stack.isEmpty() || cir.getReturnValue() == Boolean.FALSE) {
            return;
        }
        if (!(icpm$slotOwner instanceof Player player)) {
            return;
        }
        if (ICPMCurseManager.INSTANCE.isCursed(player, ICPMCurse.CANNOT_WEAR_ARMOR, true)) {
            cir.setReturnValue(false);
        }
    }
}
