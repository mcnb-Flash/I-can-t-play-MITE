package name.icpm.client.renderer

import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.model.BatModel
import net.minecraft.client.model.CreeperModel
import net.minecraft.client.model.HumanoidModel
import net.minecraft.client.model.SilverfishModel
import net.minecraft.client.model.WolfModel
import net.minecraft.client.model.ZombieModel
import net.minecraft.client.model.geom.ModelLayers
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.entity.AbstractZombieRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.EntityRenderer
import net.minecraft.client.renderer.entity.HumanoidMobRenderer
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.client.renderer.entity.RenderLayerParent
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer
import net.minecraft.client.renderer.entity.layers.RenderLayer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ambient.Bat
import net.minecraft.world.entity.monster.Zombie
import name.icpm.entity.monster.*

/**
 * ICPM R196 新增怪物渲染器
 *
 * 1.21.1 渲染系统（实体直传模型）：MobRenderer<Entity, Model<Entity>>。
 * 全部复用原版模型 + 覆盖纹理路径；人形怪物经 [ICPMHumanoidRenderer] 派生，
 * 该基类继承 HumanoidMobRenderer —— 自动挂载手持物 / 头部 / 鞘翅层，并额外挂护甲层。
 */

// ==================== 人形渲染器基类（补齐手持物 + 护甲层） ====================

/**
 * 带「手持物 + 护甲」的人形怪物渲染器基类。
 * HumanoidMobRenderer 已自带 ItemInHandLayer / CustomHeadLayer / ElytraLayer，
 * 此处再挂一层 HumanoidArmorLayer 即可显示穿戴护甲。
 */
abstract class ICPMHumanoidRenderer<T : Mob>(
    context: EntityRendererProvider.Context,
    private val texture: ResourceLocation
) : HumanoidMobRenderer<T, HumanoidModel<T>>(
    context,
    HumanoidModel(context.bakeLayer(ModelLayers.PLAYER)),
    0.5f
) {

    init {
        val inner = HumanoidModel<T>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR))
        val outer = HumanoidModel<T>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR))
        addLayer(HumanoidArmorLayer(this, inner, outer, context.modelManager))
    }

    override fun getTextureLocation(entity: T): ResourceLocation = texture
}

// ==================== 僵尸系（人形模型，覆盖纹理） ====================

class GhoulRenderer(context: EntityRendererProvider.Context) :
    ICPMHumanoidRenderer<GhoulEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/ghoul.png")
    )

class WightRenderer(context: EntityRendererProvider.Context) :
    ICPMHumanoidRenderer<WightEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/wight.png")
    )

class ShadowRenderer(context: EntityRendererProvider.Context) :
    ICPMHumanoidRenderer<ShadowEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/shadow.png")
    )

class RevenantRenderer(context: EntityRendererProvider.Context) :
    ICPMHumanoidRenderer<RevenantEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/zombie/revenant.png")
    )

class MinerZombieRenderer(context: EntityRendererProvider.Context) :
    ICPMHumanoidRenderer<MinerZombieEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/zombie/zombie.png")
    )

// ==================== 隐形潜伏者（半透明叠加 + 发光眼） ====================

class InvisibleStalkerRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<InvisibleStalkerEntity, HumanoidModel<InvisibleStalkerEntity>>(
        context,
        HumanoidModel(context.bakeLayer(ModelLayers.PLAYER)),
        0.5f
    ) {
    private val tex =
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/invisible_stalker.png")

    override fun getTextureLocation(entity: InvisibleStalkerEntity): ResourceLocation = tex

    init {
        addLayer(IcpmEyesLayer(this, tex))
    }
}

// ==================== 魔像系（人形模型，覆盖纹理） ====================

class ClayGolemRenderer(context: EntityRendererProvider.Context) :
    ICPMHumanoidRenderer<ClayGolemEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath(
            "icpm",
            "textures/entity/earth_elemental/clay/earth_elemental_clay.png"
        )
    )

// ==================== 远古亡骸领主（人形 + 护甲层，覆盖纹理） ====================

class AncientBoneLordRenderer(context: EntityRendererProvider.Context) :
    ICPMHumanoidRenderer<AncientBoneLordEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/skeleton/bone_lord.png")
    )

// ==================== 蝙蝠系（BatModel） ====================
// 注意：1.21.1 的 BatModel 绑定为 EntityModel<Bat>（非泛型），无法套用
// MobRenderer<VampireBatEntity, BatModel>（M 必须是 EntityModel<VampireBatEntity>）。
// 故直接继承 EntityRenderer<VampireBatEntity>/<NightwingEntity>，内部复用 BatModel。

open class IcpmBatRenderer<T : Bat>(
    context: EntityRendererProvider.Context,
    private val texture: ResourceLocation
) : EntityRenderer<T>(context) {
    private val model: BatModel = BatModel(context.bakeLayer(ModelLayers.BAT))

    init {
        shadowRadius = 0.3f
    }

    override fun getTextureLocation(entity: T): ResourceLocation = texture

    override fun render(
        entity: T,
        entityYaw: Float,
        partialTicks: Float,
        poseStack: PoseStack,
        buffer: MultiBufferSource,
        packedLight: Int
    ) {
        poseStack.pushPose()
        model.setupAnim(entity, 0.0f, 0.0f, partialTicks, 0.0f, 0.0f)
        val vertexConsumer = buffer.getBuffer(model.renderType(texture))
        model.renderToBuffer(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY, -1)
        poseStack.popPose()
        super.render(entity, entityYaw, partialTicks, poseStack, buffer, packedLight)
    }
}

class VampireBatRenderer(context: EntityRendererProvider.Context) :
    IcpmBatRenderer<VampireBatEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/bat/vampire.png")
    )

class NightwingRenderer(context: EntityRendererProvider.Context) :
    IcpmBatRenderer<NightwingEntity>(
        context,
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/bat/nightwing.png")
    )

// ==================== R196 补全怪物 ====================

/**
 * 火元素渲染器：人形模型 + 发光眼层（配合半透明火焰贴图实现“透明火焰体”观感）。
 */
class FireElementalRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<FireElementalEntity, HumanoidModel<FireElementalEntity>>(
        context,
        HumanoidModel(context.bakeLayer(ModelLayers.PLAYER)),
        0.5f
    ) {
    private val tex =
        ResourceLocation.fromNamespaceAndPath("icpm", "textures/entity/fire_elemental.png")

    override fun getTextureLocation(entity: FireElementalEntity): ResourceLocation = tex

    init {
        addLayer(IcpmEyesLayer(this, tex))
    }
}

/**
 * 地狱苦力怕渲染器：复用原版 CreeperModel，覆盖纹理。
 */
class InfernalCreeperRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<InfernalCreeperEntity, CreeperModel<InfernalCreeperEntity>>(
        context,
        CreeperModel(context.bakeLayer(ModelLayers.CREEPER)),
        0.5f
    ) {
    private val tex = ResourceLocation.fromNamespaceAndPath(
        "icpm",
        "textures/entity/creeper/infernal_creeper.png"
    )

    override fun getTextureLocation(entity: InfernalCreeperEntity): ResourceLocation = tex
}

/**
 * 恐狼渲染器：复用原版 WolfModel，覆盖愤怒贴图（红眼）。
 * 1.21.1 的 WolfModel<T : Wolf> 要求实体为 Wolf 子类，故 DireWolfEntity 已改为继承 Wolf。
 */
class DireWolfRenderer(
    context: EntityRendererProvider.Context,
    private val texture: ResourceLocation
) : MobRenderer<DireWolfEntity, WolfModel<DireWolfEntity>>(
    context,
    WolfModel(context.bakeLayer(ModelLayers.WOLF)),
    0.5f
) {
    override fun getTextureLocation(entity: DireWolfEntity): ResourceLocation = texture

    override fun getShadowRadius(entity: DireWolfEntity): Float =
        super.getShadowRadius(entity) * 0.9f
}

/**
 * 灰银鱼渲染器：复用原版 SilverfishModel，覆盖纹理。
 */
class HoarySilverfishRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<HoarySilverfishEntity, SilverfishModel<HoarySilverfishEntity>>(
        context,
        SilverfishModel(context.bakeLayer(ModelLayers.SILVERFISH)),
        0.4f
    ) {
    private val tex = ResourceLocation.fromNamespaceAndPath(
        "icpm",
        "textures/entity/silverfish/hoary.png"
    )

    override fun getTextureLocation(entity: HoarySilverfishEntity): ResourceLocation = tex
}

/**
 * 巨型僵尸渲染器：复用原版 ZombieModel，渲染时整体放大 ×6。
 * GiantZombieEntity 继承 Zombie，故可直接使用 AbstractZombieRenderer + ZombieModel<GiantZombieEntity>。
 */
class GiantZombieRenderer(context: EntityRendererProvider.Context) :
    AbstractZombieRenderer<GiantZombieEntity, ZombieModel<GiantZombieEntity>>(
        context,
        ZombieModel(context.bakeLayer(ModelLayers.ZOMBIE)),
        ZombieModel(context.bakeLayer(ModelLayers.ZOMBIE_INNER_ARMOR)),
        ZombieModel(context.bakeLayer(ModelLayers.ZOMBIE_OUTER_ARMOR))
    ) {
    private val tex = ResourceLocation.fromNamespaceAndPath(
        "icpm",
        "textures/entity/zombie/zombie.png"
    )

    override fun getTextureLocation(entity: Zombie): ResourceLocation = tex

    override fun scale(entity: GiantZombieEntity, poseStack: PoseStack, partialTick: Float) {
        poseStack.scale(6.0f, 6.0f, 6.0f)
    }
}

// ==================== 通用发光眼层 ====================

/**
 * 以 eyes 渲染类型整体绘制模型（配合发光贴图使眼部呈发光）。
 * 用于隐形潜伏者、火元素等“半透明/发光体”怪物。
 */
private class IcpmEyesLayer<T : Mob>(
    parent: RenderLayerParent<T, HumanoidModel<T>>,
    private val texture: ResourceLocation
) : RenderLayer<T, HumanoidModel<T>>(parent) {
    override fun render(
        poseStack: PoseStack,
        bufferSource: MultiBufferSource,
        packedLight: Int,
        entity: T,
        limbSwing: Float,
        limbSwingAmount: Float,
        partialTick: Float,
        ageInTicks: Float,
        netHeadYaw: Float,
        headPitch: Float
    ) {
        val model = getParentModel()
        val vertexConsumer = bufferSource.getBuffer(RenderType.eyes(texture))
        model.renderToBuffer(
            poseStack,
            vertexConsumer,
            0xF000F0,
            OverlayTexture.NO_OVERLAY,
            -1
        )
    }
}
