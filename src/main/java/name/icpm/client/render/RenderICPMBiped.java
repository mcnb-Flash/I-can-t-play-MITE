package name.icpm.client.render;

import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.EntityLiving;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * 固定贴图的 {@link RenderLiving}——R196 的 {@code RenderGhoul/RenderWight/RenderShadow}
 * 都只有一个贴图（{@code textures/entity/{ghoul,wight,shadow}.png}），没有变体，
 * 因此无需按状态切换。
 *
 * @param <T> 被渲染的实体类型
 */
@SideOnly(Side.CLIENT)
public class RenderICPMBiped<T extends EntityLiving> extends RenderLiving<T> {

    private final ResourceLocation texture;

    public RenderICPMBiped(RenderManager renderManager, ModelBase model, float shadowSize, ResourceLocation texture) {
        super(renderManager, model, shadowSize);
        this.texture = texture;
    }

    @Override
    protected ResourceLocation getEntityTexture(T entity) {
        return this.texture;
    }
}
