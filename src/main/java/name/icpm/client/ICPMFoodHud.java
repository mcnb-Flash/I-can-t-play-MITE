package name.icpm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.feature.food.ICPMInsulinResistanceLevel;
import name.icpm.feature.food.ICPMNutrition;

/**
 * R196 效果栏里的「营养不良 / 糖尿病（胰岛素抵抗）」两个框。
 *
 * <p><b>判决源</b> {@code InventoryEffectRenderer.java:110-170}（{@code displayDebuffEffects}）：
 * <ul>
 *   <li>框体：原版 {@code textures/gui/container/inventory.png} 的 {@code (0,166,140,32)}；</li>
 *   <li>图标：{@code GuiIngame.MITE_icons} 图集，营养不良 {@code (18,198,18,18)}、
 *       糖尿病 {@code (54,198,18,18)}，后者按档位染色（mild 黄 / moderate 金 / severe 红）；</li>
 *   <li>文字：标题白 {@code 0xFFFFFF} 在 {@code (+27, +7)}，副标题灰 {@code 0x7F7F7F} 在 {@code (+27, +17)}；</li>
 *   <li>每多一个框下移 33；</li>
 *   <li>营养不良副标题每 100 tick 在「缓慢回血速度」与「+50% 饥饿速度」之间闪烁；
 *       糖尿病副标题显示剩余抗性时间（{@code StringUtils.ticksToElapsedTime}）。</li>
 * </ul>
 *
 * <p><b>载体差异（记录口径，不是取舍）</b>：R196 这一列画在<b>物品栏界面左侧</b>
 * （{@code guiLeft - 128, guiTop}），因为 1.6.4 原版的效果列表就在容器界面里。
 * 1.12.2 把药水效果挪到了 HUD 右侧图标列，容器界面里已经没有效果区了
 * （{@code GuiContainer} 字节码里搜不到 {@code getActivePotionEffects}）。
 * 所以这里跟着 1.12.2 的载体走：<b>HUD 左上角</b>常驻显示，框的尺寸/图标/文字/闪烁逻辑仍是 R196 的。
 * 左上角在 1.12.2 是空的，不会和血量/饱食度/效果图标打架。
 */
@SideOnly(Side.CLIENT)
public final class ICPMFoodHud {

    private static final ResourceLocation ICONS = new ResourceLocation("icpm", "textures/gui/mite_icons.png");
    private static final ResourceLocation VANILLA_INV = new ResourceLocation("textures/gui/container/inventory.png");

    /** 左上角起始点（缩放后坐标）。 */
    private static final int ORIGIN_X = 2;
    private static final int ORIGIN_Y = 2;

    private ICPMFoodHud() {
    }

    @SubscribeEvent
    public static void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.HOTBAR) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        EntityPlayer player = mc.player;
        if (player == null || mc.gameSettings.hideGUI) {
            return;
        }
        boolean malnourished = ICPMNutrition.isMalnourished(player);
        boolean diabetic = ICPMNutrition.isInsulinResistant(player);
        if (!malnourished && !diabetic) {
            return;
        }

        FontRenderer font = mc.fontRenderer;
        GlStateManager.enableBlend();

        int y = ORIGIN_Y;
        if (malnourished) {
            drawBox(mc, ORIGIN_X, y);
            mc.getTextureManager().bindTexture(ICONS);
            mc.ingameGUI.drawTexturedModalRect(ORIGIN_X + 6, y + 7, 18, 198, 18, 18);

            font.drawStringWithShadow(I18n.format("effect.malnourished"), ORIGIN_X + 27, y + 7, 0xFFFFFF);
            boolean blink = (player.ticksExisted / 100) % 2 == 0;
            font.drawStringWithShadow(
                    I18n.format(blink ? "effect.malnourished.slowHealing"
                            : "effect.malnourished.plus50PercentHunger"),
                    ORIGIN_X + 27, y + 17, 0x7F7F7F);
            y += 33;
        }

        if (diabetic) {
            ICPMInsulinResistanceLevel level = ICPMNutrition.getInsulinResistanceLevel(player);
            drawBox(mc, ORIGIN_X, y);
            mc.getTextureManager().bindTexture(ICONS);

            int rgb = level == null ? 0xFFFFFF : level.getColor();
            GlStateManager.color(((rgb >> 16) & 0xFF) / 255.0F,
                    ((rgb >> 8) & 0xFF) / 255.0F, (rgb & 0xFF) / 255.0F, 1.0F);
            mc.ingameGUI.drawTexturedModalRect(ORIGIN_X + 6, y + 7, 54, 198, 18, 18);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

            font.drawStringWithShadow(I18n.format("effect.insulinResistance"), ORIGIN_X + 27, y + 7, 0xFFFFFF);
            font.drawStringWithShadow(ticksToElapsedTime(ICPMNutrition.getInsulinResistance(player)),
                    ORIGIN_X + 27, y + 17, 0x7F7F7F);
        }

    }

    private static void drawBox(Minecraft mc, int x, int y) {
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
        mc.getTextureManager().bindTexture(VANILLA_INV);
        mc.ingameGUI.drawTexturedModalRect(x, y, 0, 166, 140, 32);
    }

    /** R196 {@code StringUtils.ticksToElapsedTime}：{@code tick/20} 秒 → {@code m:ss}。 */
    private static String ticksToElapsedTime(int ticks) {
        int seconds = ticks / 20;
        int minutes = seconds / 60;
        seconds %= 60;
        return seconds < 10 ? minutes + ":0" + seconds : minutes + ":" + seconds;
    }
}
