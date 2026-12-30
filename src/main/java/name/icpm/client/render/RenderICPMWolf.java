package name.icpm.client.render;

import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderWolf;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.util.ResourceLocation;

import name.icpm.feature.mob.beast.EntityDireWolf;
import name.icpm.feature.mob.beast.EntityHellhound;

/**
 * R196 狼系贴图的 1.12.2 渲染器。
 *
 * <p>判决源 {@code RenderManager.java:236-253} 与 {@code RenderDireWolf.java:32-38}：
 * 地狱犬用 {@code hellhound/hellhound.png}，恐狼按愤怒/中立/已驯三态切
 * {@code dire_wolf/{angry,neutral,tame}.png}。R196 另有 {@code hellhound_glow.png}
 * 与 {@code dire_wolf/collar.png} 发光/项圈层，1.12.2 的 {@link RenderWolf} 无对应
 * 多层渲染入口，按平台缺表达手段记录（贴图已随资源包带入，未编造替代层）。</p>
 */
public class RenderICPMWolf extends RenderWolf {

    private static final ResourceLocation HELLHOUND = tex("hellhound/hellhound.png");
    private static final ResourceLocation DIRE_ANGRY = tex("dire_wolf/angry.png");
    private static final ResourceLocation DIRE_NEUTRAL = tex("dire_wolf/neutral.png");
    private static final ResourceLocation DIRE_TAME = tex("dire_wolf/tame.png");

    public RenderICPMWolf(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityWolf entity) {
        if (entity instanceof EntityHellhound) {
            return HELLHOUND;
        }
        if (entity instanceof EntityDireWolf) {
            if (entity.isTamed()) {
                return DIRE_TAME;
            }
            return entity.isAngry() ? DIRE_ANGRY : DIRE_NEUTRAL;
        }
        return super.getEntityTexture(entity);
    }

    private static ResourceLocation tex(String path) {
        return new ResourceLocation("icpm", "textures/entity/" + path);
    }
}
