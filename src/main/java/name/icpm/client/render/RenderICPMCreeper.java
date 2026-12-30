package name.icpm.client.render;

import net.minecraft.client.renderer.entity.RenderCreeper;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.util.ResourceLocation;

import name.icpm.feature.mob.creeper.EntityInfernalCreeper;

/**
 * R196 {@code RenderInfernalCreeper}（{@code RenderInfernalCreeper.java:1-17}）的 1.12.2 等价物。
 *
 * <p>R196 用 {@code getSubtypeName() = "infernal_creeper"} 取
 * {@code textures/entity/creeper/infernal_creeper.png}，并按
 * {@code EntityInfernalCreeper.getScale()}（= 1.0）缩放；本端贴图同名，缩放系数 1.0 无需额外处理。</p>
 */
public class RenderICPMCreeper extends RenderCreeper {

    private static final ResourceLocation INFERNAL =
            new ResourceLocation("icpm", "textures/entity/creeper/infernal_creeper.png");

    public RenderICPMCreeper(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityCreeper entity) {
        return entity instanceof EntityInfernalCreeper ? INFERNAL : super.getEntityTexture(entity);
    }
}
