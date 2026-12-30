package name.icpm.client.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.feature.mob.elemental.EntityEarthElemental;

/**
 * R196 的发光贴图层（{@code RendererLivingEntity.renderModelGlowing}，{@code :227-243}）。
 *
 * <p>原作流程：主模型照常按环境光渲染完之后，把同一模型再画一遍 —— 这次绑定
 * {@code _glow.png}、亮度锁死在最亮（{@code 0xF000F0}）、颜色置纯白。
 * 于是贴图里非透明的部分（岩浆裂纹、发光斑）不受光照影响，看起来自己在发光。</p>
 *
 * <p>1.12.2 用 {@link LayerRenderer} 承载这一层，渲染时机同为「主模型之后」，
 * 结束后把亮度贴图坐标还原成实体当前的 {@code getBrightnessForRender()}。</p>
 */
@SideOnly(Side.CLIENT)
public class LayerICPMEarthElementalGlow implements LayerRenderer<EntityEarthElemental> {

    /** 全亮亮度值，与 R196 {@code 0xF000F0} 相同。 */
    private static final int FULL_BRIGHT = 0xF000F0;

    private final RenderICPMEarthElemental renderer;

    public LayerICPMEarthElementalGlow(RenderICPMEarthElemental renderer) {
        this.renderer = renderer;
    }

    @Override
    public void doRenderLayer(EntityEarthElemental entity, float limbSwing, float limbSwingAmount,
                              float partialTicks, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        ResourceLocation glow = this.renderer.getGlowTexture(entity);
        if (glow == null || entity.isInvisible()) {
            return;
        }
        this.renderer.bindGlowTexture(glow);
        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        GlStateManager.depthMask(!entity.isInvisible());
        GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);

        int bright = FULL_BRIGHT;
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                (float) (bright % 65536), (float) (bright / 65536));
        this.renderer.getMainModel().render(entity, limbSwing, limbSwingAmount,
                ageInTicks, netHeadYaw, headPitch, scale);

        // 还原亮度贴图坐标，避免污染同一帧后续的其他实体
        int restore = entity.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit,
                (float) (restore % 65536), (float) (restore / 65536));
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
