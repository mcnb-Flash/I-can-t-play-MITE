package name.icpm.feature.livestock;

import net.minecraft.util.ResourceLocation;

/**
 * "瘦弱"贴图的路径表。
 *
 * <p>R196 的四个渲染器都按 {@code isWell()} 在正常贴图与 {@code sick} 之间切换
 * （{@code RenderCow.java:26-37}、{@code RenderPig.java:38-45}、
 * {@code RenderSheep.java:45-52}、{@code RenderChicken.java:33-40}）。
 * 贴图来自 MITE 1.6.4 资源包，已拷到 {@code assets/icpm/textures/entity/<种>/sick.png}。
 */
public final class ICPMLivestockSkins {

    private static final String[] SPECIES = {"cow", "pig", "sheep", "chicken"};
    private static final ResourceLocation[] SICK = new ResourceLocation[SPECIES.length];

    static {
        for (int i = 0; i < SPECIES.length; i++) {
            SICK[i] = new ResourceLocation("icpm", "textures/entity/" + SPECIES[i] + "/sick.png");
        }
    }

    private ICPMLivestockSkins() {
    }

    public static ResourceLocation sickCow() {
        return SICK[0];
    }

    public static ResourceLocation sickPig() {
        return SICK[1];
    }

    public static ResourceLocation sickSheep() {
        return SICK[2];
    }

    public static ResourceLocation sickChicken() {
        return SICK[3];
    }
}
