package name.icpm.client.render;

import net.minecraft.client.renderer.entity.RenderLiving;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.client.model.ModelInvisibleStalker;
import name.icpm.feature.mob.elemental.EntityEarthElemental;

/**
 * R196 {@code RenderEarthElemental}（{@code RenderEarthElemental.java:1-66}）的 1.12.2 移植。
 *
 * <p>模型用与 R196 相同的 {@link ModelInvisibleStalker}（64×32 biped，手臂前伸），
 * 阴影半径 0.5，按实体类型在 10 张贴图之间切换。</p>
 *
 * <p>R196 的 {@code setTexture(..., glow_path)} 会给每张贴图配一张 {@code _glow} 对应的全亮层
 * （{@code Render.java:55-65}），由 {@code RendererLivingEntity.renderModelGlowing}
 * 在主模型之后再画一遍（{@code RendererLivingEntity.java:227-243}）。
 * 本端用 {@link LayerICPMEarthElementalGlow} 复刻这一层。</p>
 */
@SideOnly(Side.CLIENT)
public class RenderICPMEarthElemental extends RenderLiving<EntityEarthElemental> {

    /** 与 R196 {@code RenderEarthElemental.texture_*} 索引一一对应。 */
    private static final ResourceLocation[] TEXTURES = {
            tex("stone", "earth_elemental_stone"),
            tex("stone", "earth_elemental_stone_magma"),
            tex("obsidian", "earth_elemental_obsidian"),
            tex("obsidian", "earth_elemental_obsidian_magma"),
            tex("netherrack", "earth_elemental_netherrack"),
            tex("netherrack", "earth_elemental_netherrack_magma"),
            tex("end_stone", "earth_elemental_end_stone"),
            tex("end_stone", "earth_elemental_end_stone_magma"),
            tex("clay", "earth_elemental_clay"),
            tex("clay", "earth_elemental_clay_hardened")
    };

    private static final ResourceLocation GLOW_NORMAL =
            new ResourceLocation("icpm", "textures/entity/earth_elemental/earth_elemental_glow.png");
    private static final ResourceLocation GLOW_MAGMA =
            new ResourceLocation("icpm", "textures/entity/earth_elemental/earth_elemental_magma_glow.png");

    private static ResourceLocation tex(String folder, String name) {
        return new ResourceLocation("icpm",
                "textures/entity/earth_elemental/" + folder + "/" + name + ".png");
    }

    public RenderICPMEarthElemental(RenderManager renderManager) {
        super(renderManager, new ModelInvisibleStalker(), 0.5F);
        this.addLayer(new LayerICPMEarthElementalGlow(this));
    }

    /** R196 {@code getTextures(EntityEarthElemental)} 的逐值分派。 */
    @Override
    protected ResourceLocation getEntityTexture(EntityEarthElemental entity) {
        int type = entity.getType();
        if (type == EntityEarthElemental.CLAY_NORMAL) {
            return TEXTURES[8];
        }
        if (type == EntityEarthElemental.CLAY_HARDENED) {
            return TEXTURES[9];
        }
        if (type == EntityEarthElemental.STONE_NORMAL) {
            return TEXTURES[0];
        }
        if (type == EntityEarthElemental.STONE_MAGMA) {
            return TEXTURES[1];
        }
        if (type == EntityEarthElemental.OBSIDIAN_NORMAL) {
            return TEXTURES[2];
        }
        if (type == EntityEarthElemental.OBSIDIAN_MAGMA) {
            return TEXTURES[3];
        }
        if (type == EntityEarthElemental.NETHERRACK_NORMAL) {
            return TEXTURES[4];
        }
        if (type == EntityEarthElemental.NETHERRACK_MAGMA) {
            return TEXTURES[5];
        }
        if (type == EntityEarthElemental.END_STONE_NORMAL) {
            return TEXTURES[6];
        }
        return TEXTURES[7];
    }

    /**
     * R196 {@code RenderEarthElemental.setTexture(index, name, magma)} 决定的发光层：
     * 岩浆态用 {@code earth_elemental_magma_glow}，其余（含两种黏土）用 {@code earth_elemental_glow}。
     */
    public ResourceLocation getGlowTexture(EntityEarthElemental entity) {
        if (entity.isClay()) {
            return GLOW_NORMAL;
        }
        return entity.isMagma() ? GLOW_MAGMA : GLOW_NORMAL;
    }

    /** 供发光层绑定贴图（{@code bindTexture} 在 {@code Render} 里是 protected）。 */
    public void bindGlowTexture(ResourceLocation texture) {
        this.bindTexture(texture);
    }
}
