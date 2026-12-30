package name.icpm.client.render;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderBat;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.passive.EntityBat;
import net.minecraft.util.ResourceLocation;

import name.icpm.feature.mob.bat.EntityNightwing;
import name.icpm.feature.mob.bat.EntityVampireBat;
import name.icpm.feature.mob.bat.ICPMBatBase;

/**
 * R196 蝙蝠系贴图的 1.12.2 渲染器。
 *
 * <p>判决源 {@code RenderManager.java:247}（巨蝠仍用 {@code RenderBat}）、
 * {@code RenderBat.getEntityTextures} 与 MITE 资源包
 * {@code textures/entity/bat/{vampire,nightwing}.png}。R196 另有
 * {@code *_glow.png} 发光层，1.12.2 的 {@link RenderBat} 无对应多层渲染入口，
 * 按平台缺表达手段记录（贴图已随资源包带入，未编造替代层）。</p>
 *
 * <p>巨蝠按 R196 {@code EntityBat.getScaleFactor() = 2.0} 缩放（{@code :60-67}）。</p>
 */
public class RenderICPMBat extends RenderBat {

    private static final ResourceLocation VAMPIRE =
            new ResourceLocation("icpm", "textures/entity/bat/vampire.png");
    private static final ResourceLocation NIGHTWING =
            new ResourceLocation("icpm", "textures/entity/bat/nightwing.png");

    public RenderICPMBat(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityBat entity) {
        if (entity instanceof EntityNightwing) {
            return NIGHTWING;
        }
        if (entity instanceof EntityVampireBat) {
            return VAMPIRE;
        }
        return super.getEntityTexture(entity);
    }

    @Override
    protected void preRenderCallback(EntityBat entity, float partialTicks) {
        super.preRenderCallback(entity, partialTicks);
        if (entity instanceof ICPMBatBase) {
            float scale = ((ICPMBatBase) entity).getScaleFactor();
            if (scale != 1.0F) {
                GlStateManager.scale(scale, scale, scale);
            }
        }
    }
}
