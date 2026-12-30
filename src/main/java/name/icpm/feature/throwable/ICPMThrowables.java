package name.icpm.feature.throwable;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

/**
 * R196 投掷物物品注册（1.12.2 端）：砖、下界砖、黏液球（五色胶质球）。
 *
 * <p><b>判决源</b>（{@code Item.java}）：
 * <ul>
 *   <li>{@code :199} {@code Item.brick = new ItemBrick(80, Material.clay, "brick")}
 *       —— 最大堆叠 8、可投掷（{@link ItemBrick}）；</li>
 *   <li>{@code :268} {@code Item.netherrackBrick = new ItemBrick(149, Material.stone, "netherbrick")}
 *       —— 同一行为，粒子种类不同；</li>
 *   <li>{@code :204} {@code Item.slimeBall = new ItemGelatinousSphere(85)}
 *       —— 5 个子型 {@code green/ochre/crimson/gray/black}（{@link ItemGelatinousSphere}）。</li>
 * </ul>
 *
 * <p><b>平台映射</b>：R196 是直接替换了原版的砖 / 下界砖 / 黏液球物品定义；1.12.2 的
 * {@code Items.BRICK} 等是静态 final 注册项不可替换，故本端按既有口径（同锁甲 / 曲奇 / 蛋糕）
 * 以 {@code icpm:} 新物品承载，并在 {@code ICPMVanillaRecipeRemover} 废弃对应的原版配方、
 * 在 {@link ICPMThrowableRecipes} 与 {@code CommonProxy} 里补上 R196 配方 / 熔炼。
 */
public final class ICPMThrowables {

    /** R196 {@code Item.brick}：砖，投掷伤害 1，最大堆叠 8。 */
    public static final ItemBrick BRICK = new ItemBrick("brick");

    /** R196 {@code Item.netherrackBrick}：下界砖，投掷伤害 1，最大堆叠 8。 */
    public static final ItemBrick NETHER_BRICK = new ItemBrick("netherbrick");

    /** R196 {@code Item.slimeBall}：黏液球（绿/褐/红/灰/黑五子型），可投掷。 */
    public static final ItemGelatinousSphere GELATINOUS_SPHERE = new ItemGelatinousSphere();

    static {
        BRICK.setRegistryName("icpm:brick").setTranslationKey("brick");
        NETHER_BRICK.setRegistryName("icpm:netherbrick").setTranslationKey("netherbrick");
        GELATINOUS_SPHERE.setRegistryName("icpm:gelatinous_sphere")
                .setTranslationKey("gelatinousSphere");
    }

    private ICPMThrowables() {
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(BRICK, NETHER_BRICK, GELATINOUS_SPHERE);
    }

    /** 自检用：按注册名查物品是否已注册。 */
    public static boolean isRegistered() {
        return Item.REGISTRY.getObject(new ResourceLocation("icpm", "brick")) == BRICK
                && Item.REGISTRY.getObject(new ResourceLocation("icpm", "netherbrick")) == NETHER_BRICK
                && Item.REGISTRY.getObject(new ResourceLocation("icpm", "gelatinous_sphere"))
                        == GELATINOUS_SPHERE;
    }
}
