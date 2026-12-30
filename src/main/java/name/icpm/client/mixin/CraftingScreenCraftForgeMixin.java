package name.icpm.client.mixin;

import name.icpm.client.WorkbenchCraftClientState;
import name.icpm.common.EnumQuality;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 工作台（3x3）GUI 合成进度覆盖层（客户端，Forge 1.20.1）。
 *
 * 与背包 InventoryScreenCraftForgeMixin 同范式，仅绘制：若工作台合成进行中，
 * 在结果槽上叠加进度条、百分比与品质文字。全部时间 / 品质 / 经验门控在服务端
 * ICPMWorkbenchCraftingForgeMixin + ICPMWorkbenchCraft 完成。
 */
@Mixin(CraftingScreen.class)
public class CraftingScreenCraftForgeMixin {

    @Shadow
    protected int leftPos;

    @Shadow
    protected int topPos;

    @Inject(method = "renderBg", at = @At("TAIL"))
    private void icpm$drawWorkbenchCraftProgress(GuiGraphics guiGraphics, float partialTick,
                                                 int mouseX, int mouseY, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !WorkbenchCraftClientState.isActive()) {
            return;
        }
        CraftingScreen self = (CraftingScreen) (Object) this;
        Slot resultSlot = self.getMenu().getSlot(0);
        int slotX = leftPos + resultSlot.x;
        int slotY = topPos + resultSlot.y;

        long currentTick = mc.level.getGameTime();
        float progress = WorkbenchCraftClientState.getProgress(currentTick);
        boolean complete = WorkbenchCraftClientState.isComplete(currentTick);

        // 结果槽底部向上填充的进度条
        int barMaxH = 16;
        int fillH = (int) (barMaxH * progress);
        int fillColor = complete ? 0x4000FF00 : 0x400066FF;
        guiGraphics.fill(slotX, slotY + (barMaxH - fillH), slotX + 16, slotY + barMaxH, fillColor);

        // 百分比与品质文字（结果槽下方居中）
        String pct = (int) (progress * 100) + "%";
        EnumQuality quality = EnumQuality.Companion.fromOrdinal(WorkbenchCraftClientState.getQualityOrdinal());
        String label = pct + " " + quality.getDescriptor();
        int labelWidth = mc.font.width(label);
        guiGraphics.drawString(mc.font, label, slotX + 8 - labelWidth / 2, slotY + 18, 0x808080);
    }
}
