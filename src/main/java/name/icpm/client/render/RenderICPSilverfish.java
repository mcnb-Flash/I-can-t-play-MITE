package name.icpm.client.render;

import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSilverfish;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.util.ResourceLocation;

import name.icpm.feature.mob.silverfish.EntityCopperspine;
import name.icpm.feature.mob.silverfish.EntityHoarySilverfish;
import name.icpm.feature.mob.silverfish.EntityNetherspawn;

/**
 * R196 {@code RenderSilverfish.getSilverfishTextures}（{@code :41-43}）的 1.12.2 等价物。
 *
 * <p>R196 按 {@code isNetherspawn / isCopperspine / isHoarySilverfish} 选四张贴图，
 * 索引顺序 1/2/3/0；本端按类判定返回同名贴图。</p>
 */
public class RenderICPSilverfish extends RenderSilverfish {

    private static final ResourceLocation NETHERSPAWN = tex("netherspawn.png");
    private static final ResourceLocation COPPERSPINE = tex("copperspine.png");
    private static final ResourceLocation HOARY = tex("hoary.png");

    public RenderICPSilverfish(RenderManager manager) {
        super(manager);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntitySilverfish entity) {
        if (entity instanceof EntityNetherspawn) {
            return NETHERSPAWN;
        }
        if (entity instanceof EntityCopperspine) {
            return COPPERSPINE;
        }
        if (entity instanceof EntityHoarySilverfish) {
            return HOARY;
        }
        return super.getEntityTexture(entity);
    }

    private static ResourceLocation tex(String name) {
        return new ResourceLocation("icpm", "textures/entity/silverfish/" + name);
    }
}
