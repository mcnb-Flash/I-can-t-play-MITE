package name.icpm.mixin;

import name.icpm.common.ICPMCoinHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 禁止在背包 2x2 合成格中合成木板与金属币。
 *
 * 木板（*_planks）必须在 ICPM 工作台（至少燧石工作台，tier 0）中加工；
 * 金属币必须在对应等级 ICPM 工作台合成（消耗经验）。
 * 背包内的 2x2 合成使用 InventoryMenu，与 ICPM 工作台无关，因此在此拦截：
 * 当 2x2 合成结果为木板或币时清空结果槽，使其无法在背包中合成。
 * ICPM 工作台走独立合成逻辑、不受此处影响。
 */
@Mixin(InventoryMenu.class)
public class ICPMBackpackCraftingForgeMixin {

    @Inject(method = "slotsChanged", at = @At("TAIL"), require = 1)
    private void icpm$blockPlanksInBackpack(Container container, CallbackInfo ci) {
        if (!(container instanceof CraftingContainer)) {
            return;
        }
        InventoryMenu self = (InventoryMenu) (Object) this;
        Slot resultSlot = self.getSlot(0);
        ItemStack result = resultSlot.getItem();
        if (!result.isEmpty()) {
            String path = BuiltInRegistries.ITEM.getKey(result.getItem()).getPath();
            // 木板必须用 ICPM 工作台
            if (path.endsWith("_planks")) {
                resultSlot.set(ItemStack.EMPTY);
                return;
            }
            // 金属币必须在对应等级 ICPM 工作台合成，背包 2x2 只允许分解（coin_uncraft 配方）
            if (ICPMCoinHelper.INSTANCE.xpForCoinByItem(result) > 0) {
                resultSlot.set(ItemStack.EMPTY);
            }
        }
    }
}
