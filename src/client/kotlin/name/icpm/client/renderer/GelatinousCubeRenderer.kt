package name.icpm.client.renderer

import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.model.geom.ModelLayers
import net.minecraft.client.model.SlimeModel
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.layers.SlimeOuterLayer
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.Mth
import name.icpm.entity.monster.GelatinousCubeEntity

/**
 * 黏液族渲染器：复用原版 SlimeModel，按实体贴图渲染。
 */
class GelatinousCubeRenderer(
    context: EntityRendererProvider.Context,
    private val texture: ResourceLocation
) : MobRenderer<GelatinousCubeEntity, SlimeModel<GelatinousCubeEntity>>(
    context,
    SlimeModel(context.bakeLayer(ModelLayers.SLIME)),
    0.25f
) {

    init {
        addLayer(SlimeOuterLayer(this, context.modelSet))
    }

    override fun getShadowRadius(entity: GelatinousCubeEntity): Float = entity.size * 0.25f

    override fun scale(entity: GelatinousCubeEntity, poseStack: PoseStack, partialTick: Float) {
        poseStack.scale(0.999f, 0.999f, 0.999f)
        poseStack.translate(0.0, 0.001, 0.0)
        val g = entity.size.toFloat()
        val h = entity.squish / (g * 0.5f + 1.0f)
        val i = 1.0f / (h + 1.0f)
        poseStack.scale(i * g, 1.0f / i * g, i * g)
    }

    override fun getTextureLocation(entity: GelatinousCubeEntity): ResourceLocation = texture
}
