package name.icpm.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.client.model.ModelInvisibleStalker;
import name.icpm.feature.mob.elemental.EntityFireElemental;

/**
 * R196 {@code RenderFireElemental}（{@code RenderFireElemental.java:1-33}）的 1.12.2 移植。
 *
 * <p>它是全项目最「隐形」的渲染器，三个证据叠起来才能看懂：
 * <ol>
 *   <li>{@code getModelOpacity(entity)} 直接返回 {@code 0.0f}；</li>
 *   <li>主贴图 {@code textures/entity/fire_elemental.png} 实测 64×32、2048 像素
 *       <b>alpha 全部为 0</b>；</li>
 *   <li>材质包里没有 {@code fire_elemental_glow.png}，{@code Render.setTexture} 的
 *       {@code _glow} 探测（{@code Render.java:55-65}）落空，发光层也不会画。</li>
 * </ol>
 * 也就是说 R196 的火元素<b>根本没有可见的模型</b>：玩家看到的只是
 * {@code isBurning() = true} 带出的火焰层、以及湿身时的蒸汽粒子。
 *
 * <p>本端因此不画模型（{@code renderModel} 空实现），阴影半径给 0
 * （R196 的阴影透明度同样取自 {@code getModelOpacity}，{@code Render.java:158-162}），
 * 但保留 {@code RenderLivingBase} 的 {@code doRenderShadowAndFire} 火焰层。
 * 模型仍传 {@link ModelInvisibleStalker}，只为与 R196 的构造参数一致。
 */
@SideOnly(Side.CLIENT)
public class RenderICPMFireElemental extends RenderLiving<EntityFireElemental> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("icpm", "textures/entity/fire_elemental.png");

    public RenderICPMFireElemental(RenderManager renderManager) {
        super(renderManager, new ModelInvisibleStalker(), 0.0F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityFireElemental entity) {
        return TEXTURE;
    }

    /** R196 {@code getModelOpacity = 0} → 主模型不画。 */
    @Override
    protected void renderModel(EntityFireElemental entity, float limbSwing, float limbSwingAmount,
                               float ageInTicks, float netHeadYaw, float headPitch, float scaleFactor) {
        // 空实现：R196 的火元素没有可见模型
    }
}
