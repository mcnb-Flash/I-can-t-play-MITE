package name.icpm.client.renderer

import name.icpm.entity.monster.ICPMSkeletonVariant
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.SkeletonRenderer
import net.minecraft.resources.ResourceLocation

/**
 * 骷髅变种渲染器：复用原版骷髅模型 + 护甲层，按实体类型选择纹理。
 */
class ICPMSkeletonVariantRenderer(
    context: EntityRendererProvider.Context,
    private val texture: ResourceLocation
) : SkeletonRenderer<ICPMSkeletonVariant>(context) {

    override fun getTextureLocation(entity: ICPMSkeletonVariant): ResourceLocation = texture
}
