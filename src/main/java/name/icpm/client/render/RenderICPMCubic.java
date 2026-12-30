package name.icpm.client.render;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import name.icpm.feature.cubic.EntityCubic;

/**
 * R196 胶质体系的通用渲染器。
 *
 * <p>R196 用 {@code RenderGelatinousCube} + {@code ModelGelatinousCube}（立方体模型），
 * 1.12.2 的原版 {@code ModelSlime} 与之形状一致（都是 8×8×8 的立方体躯干 + 内部小方块），
 * 直接复用，尺寸缩放逻辑照抄 1.12.2 {@code RenderSlime.preRenderCallback}。</p>
 *
 * <p>挤压（squish）动画由基类 {@link EntityCubic} 维护的三个字段驱动，
 * 与 R196 语义一致（落地压扁 −0.5、起跳拉长 1.0、每 tick ×0.6 衰减）。</p>
 */
public class RenderICPMCubic extends RenderLiving<EntityCubic> {

    private final ResourceLocation texture;

    public RenderICPMCubic(RenderManager manager, ModelBase model, float shadowSize, ResourceLocation texture) {
        super(manager, model, shadowSize);
        this.texture = texture;
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCubic entity) {
        return this.texture;
    }

    @Override
    public void doRender(EntityCubic entity, double x, double y, double z, float entityYaw, float partialTicks) {
        this.shadowSize = 0.25F * (float) entity.getSize();
        super.doRender(entity, x, y, z, entityYaw, partialTicks);
    }

    @Override
    protected void preRenderCallback(EntityCubic entity, float partialTickTime) {
        float size = (float) entity.getSize();
        float squish = (entity.prevSquishFactor
                + (entity.squishFactor - entity.prevSquishFactor) * partialTickTime)
                / (size * 0.5F + 1.0F);
        float scale = 1.0F / (squish * size + 1.0F);
        GlStateManager.scale(scale * size, scale, scale * size);
    }
}
