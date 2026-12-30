package name.icpm.client.renderer

import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.geom.ModelLayers
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import name.icpm.entity.monster.EarthElementalEntity
import name.icpm.entity.monster.EarthElementalType

/**
 * 土元素渲染器：人形模型（HumanoidModel，对应 R196 ModelInvisibleStalker 的 64×32 Steve 布局），
 * 按材质/熔岩态选择贴图；通过 EarthElementalEyesLayer 以发光贴图叠加（眼睛像素不透明）实现眼部发光。
 */
class EarthElementalRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<EarthElementalEntity, HumanoidModel<EarthElementalEntity>>(
        context,
        HumanoidModel(context.bakeLayer(ModelLayers.PLAYER)),
        0.5f
    ) {

    init {
        addLayer(EarthElementalEyesLayer(this))
    }

    override fun getTextureLocation(entity: EarthElementalEntity): ResourceLocation =
        textureFor(entity.getElementType(), entity.isMagma())

    companion object {
        private val GLOW: ResourceLocation = ResourceLocation.fromNamespaceAndPath(
            "icpm", "textures/entity/earth_elemental/earth_elemental_glow.png"
        )
        private val MAGMA_GLOW: ResourceLocation = ResourceLocation.fromNamespaceAndPath(
            "icpm", "textures/entity/earth_elemental/earth_elemental_magma_glow.png"
        )

        private fun textureFor(type: EarthElementalType, magma: Boolean): ResourceLocation {
            val name = when (type) {
                EarthElementalType.STONE -> if (magma) "stone/earth_elemental_stone_magma" else "stone/earth_elemental_stone"
                EarthElementalType.CLAY -> "clay/earth_elemental_clay"
                EarthElementalType.CLAY_HARDENED -> "clay/earth_elemental_clay_hardened"
                EarthElementalType.END_STONE -> if (magma) "end_stone/earth_elemental_end_stone_magma" else "end_stone/earth_elemental_end_stone"
                EarthElementalType.NETHERRACK -> if (magma) "netherrack/earth_elemental_netherrack_magma" else "netherrack/earth_elemental_netherrack"
                EarthElementalType.OBSIDIAN -> if (magma) "obsidian/earth_elemental_obsidian_magma" else "obsidian/earth_elemental_obsidian"
                EarthElementalType.PLANK -> "plank/earth_elemental_plank"
            }
            return ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/earth_elemental/$name.png")
        }
    }
}

/** 发光眼睛层：以 eyes 渲染类型整体绘制模型，发光贴图仅在眼睛像素不透明。 */
private class EarthElementalEyesLayer(
    parent: RenderLayerParent<EarthElementalEntity, HumanoidModel<EarthElementalEntity>>
) : RenderLayer<EarthElementalEntity, HumanoidModel<EarthElementalEntity>>(parent) {
    override fun render(
        poseStack: PoseStack,
        bufferSource: MultiBufferSource,
        packedLight: Int,
        entity: EarthElementalEntity,
        limbSwing: Float,
        limbSwingAmount: Float,
        partialTick: Float,
        ageInTicks: Float,
        netHeadYaw: Float,
        headPitch: Float
    ) {
        val tex = if (entity.isMagma()) MAGMA_GLOW else GLOW
        val model = getParentModel()
        val vertexConsumer = bufferSource.getBuffer(RenderType.eyes(tex))
        model.renderToBuffer(
            poseStack,
            vertexConsumer,
            0xF000F0,
            OverlayTexture.NO_OVERLAY,
            -1
        )
    }

    companion object {
        private val GLOW: ResourceLocation = ResourceLocation.fromNamespaceAndPath(
            "icpm", "textures/entity/earth_elemental/earth_elemental_glow.png"
        )
        private val MAGMA_GLOW: ResourceLocation = ResourceLocation.fromNamespaceAndPath(
            "icpm", "textures/entity/earth_elemental/earth_elemental_magma_glow.png"
        )
    }
}
