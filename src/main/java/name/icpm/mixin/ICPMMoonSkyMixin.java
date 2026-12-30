package name.icpm.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.moon.ICPMMoonPhase;

/**
 * R196 月亮本体染色 + 月晕 / 月环（{@code RenderGlobal.java:859-928}）的 1.12.2 移植。
 *
 * <p><b>判决源逐条</b>：</p>
 * <ul>
 *   <li>{@code :859-867} 画月亮前按血月 / 丰收月 / 蓝月给月亮贴图上色：
 *       血月 {@code (0.6,0.2,0.1)}、丰收月 {@code (1.0,0.8,0.45)}、
 *       蓝月 {@code (0.66,0.74,1.0)}，其余 {@code (1,1,1)}；alpha 一律 {@code 1-雨强}。</li>
 *   <li>{@code :883-902} 血月/蓝月「24 小时期」画 {@code halo_256.png}，
 *       边长 160，alpha 基数 0.25，天顶角 &gt; 0.77 时按 {@code 1-(ca-0.77)/(0.785-0.77)} 淡出；
 *       血月 {@code (0.6,0.2,0.1)}，蓝月 {@code (0.33,0.37,0.8)}。</li>
 *   <li>{@code :903-927} 月狗「24 小时期」画 {@code ring_128.png}，边长 80，
 *       颜色 {@code (0.4975,0.6275,0.85)}，alpha = {@code (1-雨强)*0.5} 再按
 *       0.18→0.28 淡入、0.6→0.785 淡出的四段曲线缩放。</li>
 * </ul>
 *
 * <p><b>1.12.2 注入点（用 javap 逐条对过 forgeBin 的 {@code RenderGlobal.renderSky(FI)V} 字节码）</b>：</p>
 * <ul>
 *   <li>该方法内 {@code TextureManager.bindTexture} 只出现 2 次：偏移 735 是太阳、
 *       857 是月亮 → {@code ordinal=1} 精确落在月亮贴图绑定前，此时 GL 颜色仍是
 *       偏移 693 设的 {@code (1,1,1,1-雨强)}，正是 R196 {@code :859} 的位置。</li>
 *   <li>{@code Tessellator.draw()} 出现 3 次（643 地平线 / 842 太阳 / 1043 月亮）→
 *       {@code ordinal=2, shift=AFTER} 落在月亮 quad 画完、偏移 1046
 *       {@code disableTexture2D()} 之前，正是 R196 {@code var23.draw()} 之后的位置。</li>
 * </ul>
 *
 * <p><b>混合模式核对</b>：1.12.2 在偏移 658-670 用
 * {@code tryBlendFuncSeparate(SRC_ALPHA, ONE, ONE, ZERO)}，与 R196 {@code :841 glBlendFunc(770,1)}
 * 一致，所以光晕不需要改 GL 状态、直接叠画即可。</p>
 *
 * <p><b>平台取舍</b>：R196 用 {@code renderEngine}/{@code theWorld} 两个私有成员，
 * 1.12.2 里 {@code renderEngine} 是 {@code private final}、{@code world} 是 private；
 * 按本工程铁律不用非 private 的 {@code @Shadow} 字段，改为从 {@link Minecraft} 取
 * {@code getTextureManager()} / {@code world}，语义等价、生产 SRG 环境不会崩。</p>
 */
@Mixin(RenderGlobal.class)
public abstract class ICPMMoonSkyMixin {

    private static final ResourceLocation ICPM_HALO =
            new ResourceLocation("icpm", "textures/environment/halo_256.png");
    private static final ResourceLocation ICPM_RING =
            new ResourceLocation("icpm", "textures/environment/ring_128.png");

    /** R196 {@code :859-867}：月亮本体染色。 */
    @Inject(method = "renderSky(FI)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V",
                    ordinal = 1))
    private void icpm$tintMoonDisc(float partialTicks, int pass, CallbackInfo ci) {
        World world = Minecraft.getMinecraft().world;
        if (!isOverworld(world)) {
            return;
        }
        float alpha = 1.0F - world.getRainStrength(partialTicks);
        if (ICPMMoonPhase.isBloodMoon(world)) {
            GlStateManager.color(0.6F, 0.2F, 0.1F, alpha);
        } else if (ICPMMoonPhase.isHarvestMoon(world)) {
            GlStateManager.color(1.0F, 0.8F, 0.45F, alpha);
        } else if (ICPMMoonPhase.isBlueMoon(world)) {
            GlStateManager.color(0.66F, 0.74F, 1.0F, alpha);
        }
        // 平常月相保持原版偏移 693 的 (1,1,1,alpha)，不动
    }

    /** R196 {@code :883-927}：血月/蓝月光晕与月狗光环。 */
    @Inject(method = "renderSky(FI)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/Tessellator;draw()V",
                    ordinal = 2, shift = At.Shift.AFTER))
    private void icpm$drawMoonHalo(float partialTicks, int pass, CallbackInfo ci) {
        World world = Minecraft.getMinecraft().world;
        if (!isOverworld(world)) {
            return;
        }
        boolean blood = ICPMMoonPhase.isBloodMoon(world);
        boolean blue = ICPMMoonPhase.isBlueMoon(world);
        float rainFade = 1.0F - world.getRainStrength(partialTicks);
        float celestialAngle = world.getCelestialAngle(partialTicks);

        if (blood || blue) {
            // R196 :884-889
            float alphaFactor = 0.25F;
            if (celestialAngle > 0.77F) {
                alphaFactor *= 1.0F - (celestialAngle - 0.77F) / (0.785F - 0.77F);
            }
            if (blood) {
                drawSkyQuad(ICPM_HALO, 160.0F, 0.6F, 0.2F, 0.1F, rainFade * alphaFactor);
            } else {
                drawSkyQuad(ICPM_HALO, 160.0F, 0.33F, 0.37F, 0.8F, rainFade * alphaFactor);
            }
        } else if (ICPMMoonPhase.isMoonDog(world)) {
            // R196 :904-916 四段淡入淡出
            float alphaFactor = rainFade * 0.5F;
            if (celestialAngle < 0.18F || celestialAngle > 0.785F) {
                alphaFactor = 0.0F;
            } else if (celestialAngle < 0.28F) {
                alphaFactor *= (celestialAngle - 0.18F) / (0.28F - 0.18F);
            } else if (celestialAngle > 0.6F) {
                alphaFactor *= 1.0F - (celestialAngle - 0.6F) / (0.785F - 0.6F);
            }
            if (alphaFactor > 0.0F) {
                drawSkyQuad(ICPM_RING, 80.0F, 0.4975F, 0.6275F, 0.85F, alphaFactor);
            }
        }
        // R196 :929 恢复白色；1.12.2 偏移 1146 也会恢复，这里跟着 R196 立即恢复
        GlStateManager.color(1.0F, 1.0F, 1.0F, rainFade);
    }

    /**
     * R196 {@code :897-901} / {@code :921-925} 的四顶点贴图 quad。
     * 顶点顺序、UV、y=-100、边长全部照抄。
     */
    private static void drawSkyQuad(ResourceLocation texture, float size,
                                   float r, float g, float b, float alpha) {
        if (alpha <= 0.0F) {
            return;
        }
        Minecraft.getMinecraft().getTextureManager().bindTexture(texture);
        GlStateManager.color(r, g, b, alpha);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(7, DefaultVertexFormats.POSITION_TEX); // 7 = GL11.GL_QUADS
        buffer.pos(-size, -100.0D, size).tex(0.0D, 0.0D).endVertex();
        buffer.pos(size, -100.0D, size).tex(1.0D, 0.0D).endVertex();
        buffer.pos(size, -100.0D, -size).tex(1.0D, 1.0D).endVertex();
        buffer.pos(-size, -100.0D, -size).tex(0.0D, 1.0D).endVertex();
        tessellator.draw();
    }

    private static boolean isOverworld(World world) {
        return world != null && world.provider != null && world.provider.getDimension() == 0;
    }
}
