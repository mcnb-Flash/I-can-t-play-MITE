package name.icpm.feature.food;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import name.icpm.ICPM;

/**
 * R196 食物数值表（{@code Item.java} 里每一条 {@code ItemFood / ItemMeat / ItemSeedFood / setFoodValue} 调用）。
 *
 * <p><b>口径</b>：全部数值逐条抄自 R196 源码，不做任何"看起来差不多"的估算。查询键是本端物品的
 * 注册名（{@code minecraft:bread}），带 meta 的用 {@code minecraft:fish@1}。
 *
 * <p><b>不在表里的物品</b>（MITE 没有的东西，如 1.12.2 的 beetroot / rabbit / golden_apple / clownfish /
 * pufferfish / chorus_fruit）：返回 {@code null}，调用方退回原版
 * {@code ItemFood.getHealAmount / getSaturationModifier} 语义。这不是取舍，是「R196 里没有这个物品，
 * 就没有可移植的行为」——凭空编一套数值才是失真。
 *
 * <p><b>MITE 独有食物</b>：奶酪 / 面团 / 巧克力 / 橙 / 香蕉 / 蓝莓 / 十几种碗类，
 * 1.12.2 原版没有对应物，已由 {@link ICPMFoodItems} 自建物品后直接进本表（键为 {@code icpm:xxx}）。
 * 仍未落地的只有：{@code onion} 洋葱（本端无该作物）、{@code wormRaw/wormCooked} 虫肉（本端无该生物）。
 *
 * <p>判决源行号见 {@code 1.12.2_MEMORY.md} 的「营养体系」节。
 */
public final class ICPMFoodValues {

    private ICPMFoodValues() {
    }

    private static final Map<String, ICPMFoodValue> TABLE = new HashMap<>();
    private static boolean initialised;

    /** 原版 {@code Item.java:142} appleRed = ItemFood(2, 1, 1000, f, f, t)。 */
    private static void init() {
        if (initialised) {
            return;
        }
        initialised = true;

        // ── ItemFood 7 参数版（sugar = 0）─────────────────────────────────
        // Item.java:164  bread = new ItemFood(41, Material.bread, 8, 2, false, false, false)
        put("minecraft:bread", 8, 2, 0, false, false, false);
        // Item.java:256  bakedPotato = new ItemFood(137, Material.vegetable, 6, 2, false, false, false)
        put("minecraft:baked_potato", 6, 2, 0, false, false, false);
        // Item.java:257  poisonousPotato = new ItemFood(138, Material.vegetable, 2, 0, false, false, false)
        put("minecraft:poisonous_potato", 2, 0, 0, false, false, false);
        // Item.java:259  goldenCarrot = new ItemFood(140, Material.vegetable, 1, 2, false, false, true)
        put("minecraft:golden_carrot", 1, 2, 0, false, false, true);
        // Item.java:238  spiderEye = new ItemFood(119, Material.meat, 0, 1, true, false, false)
        //   ← protein = true，sugar = 0（记忆旧表误记为有糖，已按源码修正）
        put("minecraft:spider_eye", 0, 1, 0, true, false, false);

        // ── ItemFood 带糖版 ───────────────────────────────────────────────
        // Item.java:142  appleRed = new ItemFood(4, Material.fruit, 2, 1, 1000, false, false, true)
        put("minecraft:apple", 2, 1, 1000, false, false, true);
        // Item.java:216  sugar = new ItemFood(97, Material.sugar, 1, 0, 1000, false, false, false)
        put("minecraft:sugar", 1, 0, 1000, false, false, false);
        // Item.java:220  cookie = new ItemFood(101, Material.desert, 3, 1, 250, false, false, false)
        put("minecraft:cookie", 3, 1, 250, false, false, false);
        // Item.java:223  melon = new ItemFood(104, Material.fruit, 1, 1, 1000, false, false, true)
        put("minecraft:melon", 1, 1, 1000, false, false, true);
        // Item.java:263  pumpkinPie = new ItemFood(144, Material.pie, 10, 6, 1000, true, false, true)
        put("minecraft:pumpkin_pie", 10, 6, 1000, true, false, true);

        // ── ItemSeedFood ─────────────────────────────────────────────────
        // Item.java:254  carrot = new ItemSeedFood(135, 1, 2, false, true, ...)
        put("minecraft:carrot", 1, 2, 0, false, false, true);
        // Item.java:255  potato = new ItemSeedFood(136, 3, 1, false, false, ...)
        put("minecraft:potato", 3, 1, 0, false, false, false);

        // ── ItemMeat：protein 恒 true（ItemMeat.java:15 super(..., true, has_fats, false)）──
        // Item.java:182  porkRaw   = new ItemMeat(63, 4, 4, false, false, ...)
        put("minecraft:porkchop", 4, 4, 0, true, false, false);
        // Item.java:183  porkCooked= new ItemMeat(64, 8, 8, false, true,  ...)  ← 第 4 参是 has_fats=false
        put("minecraft:cooked_porkchop", 8, 8, 0, true, false, false);
        // Item.java:212  fishRaw   = new ItemMeat(93, 3, 3, true, false, ...)   ← has_fats = true
        put("minecraft:fish@0", 3, 3, 0, true, true, false);
        // Item.java:213  fishCooked= new ItemMeat(94, 6, 6, true, true, ...)
        put("minecraft:cooked_fish@0", 6, 6, 0, true, true, false);
        // Item.java:552  fishLargeRaw    = new ItemMeat(973, 5, 5, true, false, "fish_salmon_raw")
        put("minecraft:fish@1", 5, 5, 0, true, true, false);
        // Item.java:553  fishLargeCooked = new ItemMeat(974, 10, 10, true, true, "fish_salmon_cooked")
        put("minecraft:cooked_fish@1", 10, 10, 0, true, true, false);
        // Item.java:226  beefRaw   = new ItemMeat(107, 5, 5, false, false, ...)
        put("minecraft:beef", 5, 5, 0, true, false, false);
        // Item.java:227  beefCooked= new ItemMeat(108, 10, 10, false, true, ...)
        put("minecraft:cooked_beef", 10, 10, 0, true, false, false);
        // Item.java:228  chickenRaw= new ItemMeat(109, 3, 3, false, false, ...) + 30% 中毒 20t
        put("minecraft:chicken", 3, 3, 0, true, false, false);
        // Item.java:229  chickenCooked = new ItemMeat(110, 6, 6, false, true, ...)
        put("minecraft:cooked_chicken", 6, 6, 0, true, false, false);
        // Item.java:492  lambchopRaw    = new ItemMeat(916, 3, 3, false, false, ...)
        put("minecraft:mutton", 3, 3, 0, true, false, false);
        // Item.java:493  lambchopCooked = new ItemMeat(917, 6, 6, false, true, ...)
        put("minecraft:cooked_mutton", 6, 6, 0, true, false, false);
        // Item.java:230  rottenFlesh = new ItemMeat(111, 2, 1, false, false, ...) + 80% 中毒 20t
        put("minecraft:rotten_flesh", 2, 1, 0, true, false, false);

        // ── 方块类（Block.java:2770-2772 setFoodValue）────────────────────
        put("minecraft:brown_mushroom", 1, 1, 0, false, false, false);
        put("minecraft:red_mushroom", 1, 1, 0, false, false, false);
        // Block.java:2772  cake = setFoodValue(2, 2, true, MITEConstant.egg_has_essential_fats, false)
        //   egg_has_essential_fats 默认 false（MITEConstant.java:56）
        put("minecraft:cake", 2, 2, 0, true, false, false);
        // BlockCake.java:100 的 cake_slice 是**运行期临时构造**的 ItemFood（没有注册名），
        // 所以不进修表；它由 ICPMFoodHandler.CAKE_SLICE 这个常量承载。

        // ── 碗类（Item.java setFoodValue）─────────────────────────────────
        // Item.java:152  bowlMushroomStew = setFoodValue(2, 4, false, false, false)
        put("minecraft:mushroom_stew", 2, 4, 0, false, false, false);
        // Item.java:490  bowlMilk   = setFoodValue(0, 1, true,  false, false)
        put("icpm:bowl_milk", 0, 1, 0, true, false, false);
        // Item.java:509  bowlBeefStew           = setFoodValue(16, 16, true,  false, true)
        put("icpm:beef_stew", 16, 16, 0, true, false, true);
        // Item.java:510  bowlChickenSoup        = setFoodValue(10, 10, true,  false, true)
        put("icpm:chicken_soup", 10, 10, 0, true, false, true);
        // Item.java:511  bowlVegetableSoup      = setFoodValue(6, 6, false, false, true)
        put("icpm:vegetable_soup", 6, 6, 0, false, false, true);
        // Item.java:529  bowlIceCream           = setFoodValue(5, 4, 1000, true,  false, false)
        put("icpm:ice_cream", 5, 4, 1000, true, false, false);
        // Item.java:532  bowlSalad              = setFoodValue(1, 1, false, false, true)
        put("icpm:salad", 1, 1, 0, false, false, true);
        // Item.java:538  bowlCreamOfMushroomSoup= setFoodValue(3, 5, true,  false, false)
        put("icpm:cream_of_mushroom_soup", 3, 5, 0, true, false, false);
        // Item.java:539  bowlCreamOfVegetableSoup = setFoodValue(7, 7, true, false, true)
        put("icpm:cream_of_vegetable_soup", 7, 7, 0, true, false, true);
        // Item.java:540  bowlPumpkinSoup        = setFoodValue(1, 2, false, false, true)
        put("icpm:pumpkin_soup", 1, 2, 0, false, false, true);
        // Item.java:546  bowlMashedPotato       = setFoodValue(12, 8, true, false, false)
        put("icpm:mashed_potato", 12, 8, 0, true, false, false);
        // Item.java:547  bowlSorbet             = setFoodValue(4, 2, 2000, false, false, true)
        put("icpm:sorbet", 4, 2, 2000, false, false, true);
        // Item.java:549  bowlPorridge           = setFoodValue(4, 2, 2000, false, false, true)
        put("icpm:porridge", 4, 2, 2000, false, false, true);
        // Item.java:550  bowlCereal             = setFoodValue(4, 2, 1000, true, false, false)
        put("icpm:cereal", 4, 2, 1000, true, false, false);

        // ── MITE 独有散装食物（1.12.2 端自建物品，见 ICPMFoodItems）──────────
        // Item.java:506  dough = new ItemFood(929, Material.dough, 6, 2, false, false, false)
        put("icpm:dough", 6, 2, 0, false, false, false);
        // Item.java:504  cheese = new ItemFood(927, Material.cheese, 3, 3, true, false, false)
        put("icpm:cheese", 3, 3, 0, true, false, false);
        // Item.java:507  chocolate = new ItemFood(930, Material.desert, 3, 3, 1000, false, false, false)
        put("icpm:chocolate", 3, 3, 1000, false, false, false);
        // Item.java:535  orange      = new ItemFood(962, Material.fruit, 2, 1, 1000, false, false, true)
        put("icpm:orange", 2, 1, 1000, false, false, true);
        // Item.java:536  banana      = new ItemFood(963, Material.fruit, 2, 1, 1000, false, false, true)
        put("icpm:banana", 2, 1, 1000, false, false, true);
        // Item.java:541  blueberries = new ItemFood(969, Material.fruit, 1, 1, 1000, false, false, true)
        put("icpm:blueberries", 1, 1, 1000, false, false, true);
        // Item.java:508  onion = new ItemSeedFood(931, 1, 1, false, true, ...)
        //   第 4 参 has_protein=false，第 5 参 has_phytonutrients=true（fats 恒 false）
        put("icpm:onion", 1, 1, 0, false, false, true);

        // ── 牛奶桶（ItemBucketMilk.java:21 setFoodValue(0, 4, true, false, false)）──
        // 1.12.2 牛奶桶不经过 ItemFood，由 ICPMDrinkMixin 在 onItemUseFinish 里投喂本表。
        put("minecraft:milk_bucket", 0, 4, 0, true, false, false);

        ICPM.LOGGER.info("[ICPM] R196 食物数值表载入 {} 条", TABLE.size());
    }

    private static void put(String key, int satiation, int nutrition, int sugar,
                            boolean protein, boolean fats, boolean phyto) {
        TABLE.put(key, new ICPMFoodValue(satiation, nutrition, sugar, protein, fats, phyto));
    }

    /**
     * 查表。先按 {@code name@meta}，再按 {@code name}。查不到返回 {@code null}（= R196 无此物品）。
     */
    @Nullable
    public static ICPMFoodValue get(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        return get(stack.getItem(), stack.getMetadata());
    }

    @Nullable
    public static ICPMFoodValue get(Item item, int meta) {
        init();
        if (item == null || item == Items.AIR) {
            return null;
        }
        String name = item.getRegistryName() == null ? "" : item.getRegistryName().toString();
        ICPMFoodValue v = TABLE.get(name + "@" + meta);
        if (v != null) {
            return v;
        }
        return TABLE.get(name);
    }

    /** 只有带 meta 区分的物品（鱼）需要特殊分支。 */
    public static boolean isMetaSensitive(Item item) {
        return item == Items.FISH || item == Items.COOKED_FISH;
    }

    /**
     * 启动期自检：把表里的每个键拿去注册表解析，列出解析不到的条目。
     *
     * <p>作用是抓「注册名写错」（例如把 {@code cooked_fish} 拼成 {@code cooked_fish_raw}）——
     * 这类错误不会报异常，只会让某个食物悄悄退回原版数值。列出来的条目里，
     * {@code icpm:cake_slice} 这类是 MITE 独有物品（本端还没有），属于已知空缺。
     */
    public static void validate() {
        init();
        int resolved = 0;
        StringBuilder missing = new StringBuilder();
        for (String key : TABLE.keySet()) {
            String name = key.contains("@") ? key.substring(0, key.indexOf('@')) : key;
            Item item = Item.getByNameOrId(name);
            if (item == null || item == Items.AIR) {
                if (missing.length() > 0) {
                    missing.append(", ");
                }
                missing.append(key);
            } else {
                ++resolved;
            }
        }
        ICPM.LOGGER.info("[ICPM] R196 食物表校验：{} 条可解析，{} 条本端无此物品{}",
                resolved, TABLE.size() - resolved,
                missing.length() == 0 ? "" : "（" + missing + "）");
    }
}
