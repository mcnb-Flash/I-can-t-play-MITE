package name.icpm.mixin;

import name.icpm.common.ICPMWorkbenchCraft;
import name.icpm.inventory.ICPMWorkbenchMenu;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 工作台（3x3）结果槽时间 / 品质门控（Forge 1.20.1）。
 *
 * 服务端拦截 AbstractContainerMenu.clicked（与背包 2x2 的
 * {@link ICPMInventoryCraftingForgeMixin} 同范式，守卫互斥：
 * InventoryMenu vs ICPMWorkbenchMenu）：
 *   - slot 0 左键：未开始 → startWorkbenchCraft（计时）；进行中 → takeWorkbenchCraft（校验完成再产出）；
 *   - slot 0 右键：cycleQuality（R196 SlotCrafting.tryIncrementCraftingResultIndex）；
 *   - slot 1~9 改动：若进行中则 cancel，防改网格白嫖。
 * 始终取消原版结果槽即时取走。
 */
@Mixin(AbstractContainerMenu.class)
public abstract class ICPMWorkbenchCraftingForgeMixin {

    @Inject(method = "clicked", at = @At("HEAD"), cancellable = true)
    private void icpm$gateWorkbenchCraft(int slotId, int button, ClickType clickType,
                                         Player player, CallbackInfo ci) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        AbstractContainerMenu self = (AbstractContainerMenu) (Object) this;
        if (!(self instanceof ICPMWorkbenchMenu menu)) {
            return;
        }

        if (slotId == 0) {
            if (button == 1) {
                ICPMWorkbenchCraft.INSTANCE.cycleQuality(serverPlayer, menu);
            } else if (button == 0) {
                if (!ICPMWorkbenchCraft.INSTANCE.isActive(serverPlayer.getUUID())) {
                    ICPMWorkbenchCraft.INSTANCE.startWorkbenchCraft(serverPlayer, menu);
                } else {
                    ICPMWorkbenchCraft.INSTANCE.takeWorkbenchCraft(serverPlayer, menu);
                }
            }
            ci.cancel();
            return;
        }

        if (slotId >= 1 && slotId <= 9 && ICPMWorkbenchCraft.INSTANCE.isActive(serverPlayer.getUUID())) {
            ICPMWorkbenchCraft.INSTANCE.cancel(serverPlayer);
        }
    }

    /** 关闭工作台界面时清空进行中的合成状态并同步客户端，避免进度条残留 */
    @Inject(method = "removed", at = @At("HEAD"))
    private void icpm$clearWorkbenchCraftOnClose(Player player, CallbackInfo ci) {
        if (player instanceof ServerPlayer serverPlayer
                && (Object) this instanceof ICPMWorkbenchMenu
                && ICPMWorkbenchCraft.INSTANCE.isActive(serverPlayer.getUUID())) {
            ICPMWorkbenchCraft.INSTANCE.cancel(serverPlayer);
        }
    }
}
