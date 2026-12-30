package name.icpm.client.renderer

import name.icpm.entity.monster.HellhoundEntity
import net.minecraft.client.model.WolfModel
import net.minecraft.client.model.geom.ModelLayers
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.resources.ResourceLocation

/**
 * 地狱犬渲染器：复用原版狼模型 + 覆盖纹理。
 * HellhoundEntity 已改为继承 Wolf，故可直接使用 WolfModel<HellhoundEntity>。
 */
class HellhoundRenderer(
    context: EntityRendererProvider.Context,
    private val texture: ResourceLocation
) : MobRenderer<HellhoundEntity, WolfModel<HellhoundEntity>>(
    context,
    WolfModel(context.bakeLayer(ModelLayers.WOLF)),
    0.5f
) {

    override fun getTextureLocation(entity: HellhoundEntity): ResourceLocation = texture

    override fun getShadowRadius(entity: HellhoundEntity): Float =
        super.getShadowRadius(entity) * 0.9f
}
