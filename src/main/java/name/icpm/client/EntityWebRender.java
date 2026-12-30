package name.icpm.client;

import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.feature.mob.EntityWeb;

/**
 * 吐丝弹射物渲染器（1.12.2）。
 *
 * <p>吐丝为高速短生命投射物，渲染为不可见（R196 亦为小投射物，不单独建模）。
 * 仅占位以避免实体无渲染器时的查找异常。</p>
 */
@SideOnly(Side.CLIENT)
public class EntityWebRender extends Render<EntityWeb> {

    public EntityWebRender(RenderManager renderManager) {
        super(renderManager);
    }

    @Override
    public void doRender(EntityWeb entity, double x, double y, double z, float entityYaw, float partialTicks) {
        // 不可见
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityWeb entity) {
        return null;
    }
}
