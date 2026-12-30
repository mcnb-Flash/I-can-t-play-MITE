package name.icpm.feature.food;

import net.minecraft.item.Item;
import net.minecraft.item.ItemFood;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

/**
 * MITE 独有食物物品的 1.12.2 注册（R196 {@code Item.java:504-550} 那一段）。
 *
 * <p>为什么必须自建物品：{@link ICPMFoodValues} 只能给<b>已存在</b>的物品挂数值。
 * 奶酪 / 面团 / 巧克力 / 水果 / 十几种碗类在 1.12.2 原版里没有对应物，
 * 光有数值表是空的，合成链也断在那里。贴图取自 MITE 1.6.4 原版材质包
 * （{@code textures/items/food/} 与 {@code textures/items/bowls/}）。
 *
 * <p>数值一律不写在构造参数里，全部集中在 {@link ICPMFoodValues} 表（键 = 注册名），
 * 保证「一处改，全局改」，也避免 {@code ItemFood} 的 {@code healAmount} 与 R196 数值打架。
 */
public final class ICPMFoodItems {

    private ICPMFoodItems() {
    }

    // ── 非食物材料 ──────────────────────────────────────────────────────
    /** {@code Item.java:505} flour = new Item(928, Material.flour, "food/flour")，不可食。 */
    public static final Item FLOUR = mat("flour");
    /**
     * {@code Item.java:491} bowlWater = new ItemBowl(911, Material.water, "bowl_water")，无食物值、不可食。
     * 它是 {@code ItemBowl}，所以堆叠上限跟其它碗一样是 1（{@code ItemBowl.java:26-28} 的构造参数）。
     */
    public static final Item BOWL_WATER = mat("bowl_water", 1);

    // ── 普通食物 ────────────────────────────────────────────────────────
    /** {@code Item.java:506} dough = new ItemFood(929, Material.dough, 6, 2, false, false, false)。 */
    public static final ItemFood DOUGH = food("dough");
    /** {@code Item.java:504} cheese = new ItemFood(927, Material.cheese, 3, 3, true, false, false)。 */
    public static final ItemFood CHEESE = food("cheese");
    /** {@code Item.java:507} chocolate = new ItemFood(930, Material.desert, 3, 3, 1000, false, false, false)。 */
    public static final ItemFood CHOCOLATE = food("chocolate");
    /** {@code Item.java:535} orange = new ItemFood(962, Material.fruit, 2, 1, 1000, false, false, true)。 */
    public static final ItemFood ORANGE = food("orange");
    /** {@code Item.java:536} banana = new ItemFood(963, Material.fruit, 2, 1, 1000, false, false, true)。 */
    public static final ItemFood BANANA = food("banana");
    /** {@code Item.java:541} blueberries = new ItemFood(969, Material.fruit, 1, 1, 1000, false, false, true)。 */
    public static final ItemFood BLUEBERRIES = food("blueberries");
    /** {@code Item.java:508} onion = new ItemSeedFood(931, 1, 1, false, true, ...)：既是种子也是食物。 */
    public static final ItemICPMOnion ONION = new ItemICPMOnion();

    // ── 碗类（ItemBowl）─────────────────────────────────────────────────
    /** {@code Item.java:490} bowlMilk，setFoodValue(0, 1, true, false, false) + setAlwaysEdible。 */
    public static final ItemICPMBowl MILK_BOWL = bowl("bowl_milk", true);
    /** {@code Item.java:509} bowlBeefStew，setFoodValue(16, 16, true, false, true)。 */
    public static final ItemICPMBowl BEEF_STEW = bowl("beef_stew", false);
    /** {@code Item.java:510} bowlChickenSoup，setFoodValue(10, 10, true, false, true)。 */
    public static final ItemICPMBowl CHICKEN_SOUP = bowl("chicken_soup", false);
    /** {@code Item.java:511} bowlVegetableSoup，setFoodValue(6, 6, false, false, true)。 */
    public static final ItemICPMBowl VEGETABLE_SOUP = bowl("vegetable_soup", false);
    /** {@code Item.java:529} bowlIceCream，setFoodValue(5, 4, 1000, true, false, false)。 */
    public static final ItemICPMBowl ICE_CREAM = bowl("ice_cream", false);
    /** {@code Item.java:532} bowlSalad，setFoodValue(1, 1, false, false, true)。 */
    public static final ItemICPMBowl SALAD = bowl("salad", false);
    /** {@code Item.java:538} bowlCreamOfMushroomSoup，setFoodValue(3, 5, true, false, false)。 */
    public static final ItemICPMBowl CREAM_OF_MUSHROOM_SOUP = bowl("cream_of_mushroom_soup", false);
    /** {@code Item.java:539} bowlCreamOfVegetableSoup，setFoodValue(7, 7, true, false, true)。 */
    public static final ItemICPMBowl CREAM_OF_VEGETABLE_SOUP = bowl("cream_of_vegetable_soup", false);
    /** {@code Item.java:540} bowlPumpkinSoup，setFoodValue(1, 2, false, false, true)。 */
    public static final ItemICPMBowl PUMPKIN_SOUP = bowl("pumpkin_soup", false);
    /** {@code Item.java:546} bowlMashedPotato，setFoodValue(12, 8, true, false, false)。 */
    public static final ItemICPMBowl MASHED_POTATO = bowl("mashed_potato", false);
    /** {@code Item.java:547} bowlSorbet，setFoodValue(4, 2, 2000, false, false, true)。 */
    public static final ItemICPMBowl SORBET = bowl("sorbet", false);
    /** {@code Item.java:549} bowlPorridge，setFoodValue(4, 2, 2000, false, false, true)。 */
    public static final ItemICPMBowl PORRIDGE = bowl("porridge", false);
    /** {@code Item.java:550} bowlCereal，setFoodValue(4, 2, 1000, true, false, false)。 */
    public static final ItemICPMBowl CEREAL = bowl("cereal", false);

    private static Item mat(String name) {
        return mat(name, 64);
    }

    private static Item mat(String name, int maxStack) {
        Item item = new Item();
        item.setRegistryName("icpm:" + name);
        item.setTranslationKey(name);
        item.setMaxStackSize(maxStack);
        item.setCreativeTab(ICPM.CREATIVE_TAB);
        return item;
    }

    private static ItemFood food(String name) {
        ItemFood item = new ItemFood(0, 0.0F, false);
        item.setRegistryName("icpm:" + name);
        item.setTranslationKey(name);
        item.setCreativeTab(ICPM.CREATIVE_TAB);
        return item;
    }

    private static ItemICPMBowl bowl(String name, boolean milk) {
        return new ItemICPMBowl(name, milk);
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(
                FLOUR, BOWL_WATER,
                DOUGH, CHEESE, CHOCOLATE, ORANGE, BANANA, BLUEBERRIES, ONION,
                MILK_BOWL, BEEF_STEW, CHICKEN_SOUP, VEGETABLE_SOUP, ICE_CREAM, SALAD,
                CREAM_OF_MUSHROOM_SOUP, CREAM_OF_VEGETABLE_SOUP, PUMPKIN_SOUP,
                MASHED_POTATO, SORBET, PORRIDGE, CEREAL);
    }

    /** 自检用：确认每个物品都真的进了注册表。 */
    public static int countRegistered() {
        Item[] all = {
                FLOUR, BOWL_WATER, DOUGH, CHEESE, CHOCOLATE, ORANGE, BANANA, BLUEBERRIES, ONION,
                MILK_BOWL, BEEF_STEW, CHICKEN_SOUP, VEGETABLE_SOUP, ICE_CREAM, SALAD,
                CREAM_OF_MUSHROOM_SOUP, CREAM_OF_VEGETABLE_SOUP, PUMPKIN_SOUP,
                MASHED_POTATO, SORBET, PORRIDGE, CEREAL
        };
        int ok = 0;
        for (Item item : all) {
            ResourceLocation rl = item.getRegistryName();
            if (rl != null && Item.REGISTRY.getObject(rl) == item) {
                ++ok;
            }
        }
        return ok;
    }
}
