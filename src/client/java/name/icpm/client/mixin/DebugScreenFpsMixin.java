package name.icpm.client.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.DebugScreenOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * F3 调试屏精简体：
 * 按 F3 时仅在左上角绘制一行当前帧率数字，屏蔽原版完整调试条目、提示行与性能图表，
 * 与 R196 GuiIngame.renderGameOverlay 普通模式的单行 FPS 行为一致。
 * 颜色使用满 alpha（0xFFE0E0E0），否则 1.21 渲染时文字不可见。
 */
@Mixin(DebugScreenOverlay.class)
public class DebugScreenFpsMixin {

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void icpm$fpsOnly(GuiGraphics guiGraphics, CallbackInfo ci) {
        Minecraft mc = Minecraft.getInstance();
        // 与 1.21 一致的 F3 显示门控（含 F1 隐藏 GUI 判定）
        if (!mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        guiGraphics.drawString(mc.font, String.valueOf(mc.getFps()), 2, 2, 0xFFE0E0E0);
        ci.cancel();
    }
}
