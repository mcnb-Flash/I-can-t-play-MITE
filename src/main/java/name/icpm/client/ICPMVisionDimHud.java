package name.icpm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.feature.mob.ICPMVisionDimmingClient;

/**
 * R196 {@code GuiIngame.renderVisionDim}（{@code GuiIngame.java:142-143,741-760}）的
 * 1.12.2 客户端渲染层：暗影 / 夜翼命中玩家后整屏逐渐变黑。
 *
 * <p><b>判决源逐条</b>：</p>
 * <ul>
 *   <li>{@code :142}：{@code interpolated = thePlayer.vision_dimming - partialTicks*0.01f}，
 *       只有 &gt; 0.01 才画；</li>
 *   <li>{@code :143}：传入 {@code min(interpolated, 0.9f)}；</li>
 *   <li>{@code :742-748}：关纹理、关深度、depthMask(false)、
 *       {@code glBlendFunc(770,771)}、{@code glColor4f(0,0,0,min(v,1.0f))}、关 alpha test；</li>
 *   <li>{@code :749-755}：在 z=-90 画一个覆盖全屏的无纹理 quad；</li>
 *   <li>{@code :756-759}：恢复 depthMask / 深度 / alpha test / 白色。</li>
 * </ul>
 *
 * <p><b>载体等价</b>：1.12.2 的 {@link Gui#drawRect(int, int, int, int, int)} 内部做的就是
 * 「关纹理 → enableBlend → disableAlpha → tryBlendFuncSeparate(SRC_ALPHA,
 * ONE_MINUS_SRC_ALPHA, ONE, ZERO) → 画 POSITION_COLOR quad → 恢复」，
 * 与 R196 的 GL 调用逐条一致，所以直接复用，不重写 Tessellator。</p>
 *
 * <p><b>挂载点</b>：R196 的顺序是 vignette → 南瓜头盔 → 传送门漩涡 → <b>visionDim</b>
 * → 其它 HUD。Forge 的 {@code RenderGameOverlayEvent} 里 PORTAL 在 VIGNETTE 之后、
 * 准星/血条/快捷栏之前，故挂在 {@code Post(PORTAL)}，保证只盖住 3D 画面、不盖住后画的 HUD。</p>
 */
@SideOnly(Side.CLIENT)
public final class ICPMVisionDimHud {

    /** 换世界检测：R196 的客户端字段随玩家对象重建，本端用静态值，故显式清零。 */
    private static Object lastWorld;

    private ICPMVisionDimHud() {
    }

    /**
     * R196 {@code EntityPlayer.java:709} 的客户端每 tick 衰减 +
     * {@code EntityClientPlayerMP.java:159-160} 的 10 tick 上报。
     *
     * <p>用 {@code ClientTickEvent} 而不是 {@code PlayerTickEvent}：后者在多人客户端
     * 会为每个可见玩家各触发一次，会把衰减速率和上报次数放大 N 倍。</p>
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || mc.player == null) {
            lastWorld = mc.world;
            return;
        }
        if (mc.world != lastWorld) {
            lastWorld = mc.world;
            ICPMVisionDimmingClient.reset();
        }
        ICPMVisionDimmingClient.tick();
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.PORTAL) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.gameSettings.hideGUI) {
            return;
        }
        float interpolated = ICPMVisionDimmingClient.get() - event.getPartialTicks() * 0.01F;
        if (interpolated <= 0.01F) {
            return;
        }
        float alpha = Math.min(interpolated, 0.9F);
        int argb = ((int) (Math.min(alpha, 1.0F) * 255.0F) << 24);
        Gui.drawRect(0, 0, event.getResolution().getScaledWidth(),
                event.getResolution().getScaledHeight(), argb);
    }
}
