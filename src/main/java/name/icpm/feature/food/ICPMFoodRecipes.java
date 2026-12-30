package name.icpm.feature.food;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.util.NonNullList;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistry;

/**
 * MITE 食物合成链（R196 {@code RecipesMITE.java:70-120} 逐条搬）。
 *
 * <p>全部是无序配方，与 R196 的 {@code addShapelessRecipe} 一一对应。材料名按 1.12.2 注册名替换：
 * <ul>
 *   <li>{@code Item.flour} → {@code icpm:flour}；{@code Item.bowlEmpty} → {@code minecraft:bowl}；</li>
 *   <li>{@code Item.bowlWater} → {@code icpm:bowl_water}；{@code Item.bowlMilk} → {@code icpm:bowl_milk}；</li>
 *   <li>{@code Item.dyePowder:3}（可可豆）→ {@code minecraft:dye@3}；</li>
 *   <li>{@code Item.bucketIronMilk / bucketIronWater} → {@code minecraft:milk_bucket / water_bucket}
 *       （MITE 是金属桶，本端只有原版桶）。</li>
 * </ul>
 *
 * <p><b>桶的回收</b>：R196 的桶是 {@code ItemVessel}，{@code setContainerItem(空桶)}。
 * 1.12.2 的 {@code ShapelessRecipes.getRemainingItems} 只认 {@code Item.getContainerItem}，
 * 而 {@code ItemBucket} 没实现它，直接搬会<b>把桶一起吃掉</b>。
 * 所以「桶 + N 碗 → N 碗液体」这类配方改用 {@link KeepingBucket}，在合成剩余物里把桶还回去。
 *
 * <p><b>洋葱已落地</b>：{@code chicken_soup} / {@code vegetable_soup} /
 * {@code cream_of_vegetable_soup} 原来因为本端没有 {@code Item.onion} 而留空，
 * 2026-11-04 补上洋葱作物（{@code feature/farming/ICPMOnionBlock}）与物品（{@code icpm:onion}）后三条已接通。
 *
 * <p>另外把 R196 用 {@code for} 循环批量注册的"一次合成多个"变体也补齐了：
 * 奶酪 1~9 块、牛奶碗 1~4、水碗 1~4、面团 1~4、曲奇 4/8/12/16。
 */
public final class ICPMFoodRecipes {

    private ICPMFoodRecipes() {
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void register(RegistryEvent.Register<IRecipe> event) {
        IForgeRegistry<IRecipe> reg = event.getRegistry();

        // RecipesMITE:90  dough ← flour + bowlWater
        add(reg, "dough", stack(ICPMFoodItems.DOUGH),
                ing(ICPMFoodItems.FLOUR), ing(ICPMFoodItems.BOWL_WATER));

        // RecipesMITE:71-72  cheese ← 4 bowlMilk（一次 4 碗出 1 块；8 碗出 2 块）
        add(reg, "cheese", stack(ICPMFoodItems.CHEESE, 1),
                ing(ICPMFoodItems.MILK_BOWL), ing(ICPMFoodItems.MILK_BOWL),
                ing(ICPMFoodItems.MILK_BOWL), ing(ICPMFoodItems.MILK_BOWL));
        add(reg, "cheese_double", stack(ICPMFoodItems.CHEESE, 2),
                ing(ICPMFoodItems.MILK_BOWL), ing(ICPMFoodItems.MILK_BOWL),
                ing(ICPMFoodItems.MILK_BOWL), ing(ICPMFoodItems.MILK_BOWL),
                ing(ICPMFoodItems.MILK_BOWL), ing(ICPMFoodItems.MILK_BOWL),
                ing(ICPMFoodItems.MILK_BOWL), ing(ICPMFoodItems.MILK_BOWL));

        // RecipesMITE:73  chocolate ← cocoaBeans + sugar
        add(reg, "chocolate", stack(ICPMFoodItems.CHOCOLATE),
                ing(Items.DYE, 3), ing(Items.SUGAR));

        // RecipesMITE:105  cookie ×4 ← dough + chocolate
        add(reg, "cookie_from_dough", stack(Items.COOKIE, 4),
                ing(ICPMFoodItems.DOUGH), ing(ICPMFoodItems.CHOCOLATE));

        // RecipesMITE:70  cake ← flour + sugar + egg + bowlMilk
        // 1.12.2 的蛋糕物品是 ItemBlockSpecial(Blocks.CAKE)，注册在 Items.CAKE；
        // Blocks.CAKE 本身没有 ItemBlock，Item.getItemFromBlock(Blocks.CAKE) 返回 null，
        // 会让这份配方的输出变成空栈（javap -p net.minecraft.init.Items 实证 Items.CAKE 存在）。
        add(reg, "cake_from_flour", stack(Items.CAKE),
                ing(ICPMFoodItems.FLOUR), ing(Items.SUGAR), ing(Items.EGG),
                ing(ICPMFoodItems.MILK_BOWL));

        // RecipesMITE:107  beefStew ← beefCooked + brownMushroom + potato + bowlWater
        add(reg, "beef_stew", stack(ICPMFoodItems.BEEF_STEW),
                ing(Items.COOKED_BEEF), ing(Item.getItemFromBlock(Blocks.BROWN_MUSHROOM)),
                ing(Items.POTATO), ing(ICPMFoodItems.BOWL_WATER));

        // RecipesMITE:89  4 bowlMilk ← milkBucket + 4 bowlEmpty（桶回收）
        addKeepingBucket(reg, "bowl_milk_from_bucket", stack(ICPMFoodItems.MILK_BOWL, 4),
                Items.MILK_BUCKET,
                ing(Items.BOWL), ing(Items.BOWL), ing(Items.BOWL), ing(Items.BOWL));

        // RecipesMITE:99  4 bowlWater ← waterBucket + 4 bowlEmpty（桶回收）
        addKeepingBucket(reg, "bowl_water_from_bucket", stack(ICPMFoodItems.BOWL_WATER, 4),
                Items.WATER_BUCKET,
                ing(Items.BOWL), ing(Items.BOWL), ing(Items.BOWL), ing(Items.BOWL));

        // RecipesMITE:109  iceCream ← chocolate + bowlMilk + snowball
        add(reg, "ice_cream_from_chocolate", stack(ICPMFoodItems.ICE_CREAM),
                ing(ICPMFoodItems.CHOCOLATE), ing(ICPMFoodItems.MILK_BOWL), ing(Items.SNOWBALL));
        // RecipesMITE:110  iceCream ← cocoaBeans + sugar + bowlMilk + snowball
        add(reg, "ice_cream_from_cocoa", stack(ICPMFoodItems.ICE_CREAM),
                ing(Items.DYE, 3), ing(Items.SUGAR), ing(ICPMFoodItems.MILK_BOWL), ing(Items.SNOWBALL));

        // RecipesMITE:112  salad ← 3 yellowFlower + bowlEmpty
        add(reg, "salad", stack(ICPMFoodItems.SALAD),
                ing(Item.getItemFromBlock(Blocks.YELLOW_FLOWER)),
                ing(Item.getItemFromBlock(Blocks.YELLOW_FLOWER)),
                ing(Item.getItemFromBlock(Blocks.YELLOW_FLOWER)),
                ing(Items.BOWL));

        // RecipesMITE:113  creamOfMushroomSoup ← 2 brownMushroom + bowlMilk
        add(reg, "cream_of_mushroom_soup", stack(ICPMFoodItems.CREAM_OF_MUSHROOM_SOUP),
                ing(Item.getItemFromBlock(Blocks.BROWN_MUSHROOM)),
                ing(Item.getItemFromBlock(Blocks.BROWN_MUSHROOM)),
                ing(ICPMFoodItems.MILK_BOWL));

        // RecipesMITE:115  pumpkinSoup ← pumpkin + bowlWater
        add(reg, "pumpkin_soup", stack(ICPMFoodItems.PUMPKIN_SOUP),
                ing(Item.getItemFromBlock(Blocks.PUMPKIN)), ing(ICPMFoodItems.BOWL_WATER));

        // RecipesMITE:116  mashedPotato ← bakedPotato + cheese + bowlMilk
        add(reg, "mashed_potato", stack(ICPMFoodItems.MASHED_POTATO),
                ing(Items.BAKED_POTATO), ing(ICPMFoodItems.CHEESE), ing(ICPMFoodItems.MILK_BOWL));

        // RecipesMITE:117  sorbet ← orange + sugar + snowball + bowlEmpty
        add(reg, "sorbet", stack(ICPMFoodItems.SORBET),
                ing(ICPMFoodItems.ORANGE), ing(Items.SUGAR), ing(Items.SNOWBALL), ing(Items.BOWL));

        // RecipesMITE:118  porridge ← seeds + blueberries + sugar + bowlWater
        add(reg, "porridge", stack(ICPMFoodItems.PORRIDGE),
                ing(Items.WHEAT_SEEDS), ing(ICPMFoodItems.BLUEBERRIES), ing(Items.SUGAR),
                ing(ICPMFoodItems.BOWL_WATER));

        // RecipesMITE:119  cereal ← wheat + sugar + bowlMilk
        add(reg, "cereal", stack(ICPMFoodItems.CEREAL),
                ing(Items.WHEAT), ing(Items.SUGAR), ing(ICPMFoodItems.MILK_BOWL));

        // ── 依赖洋葱的三条（RecipesMITE:108/111/114）────────────────────────
        // RecipesMITE:108  chickenSoup ← chickenCooked + carrot + onion + bowlWater
        add(reg, "chicken_soup", stack(ICPMFoodItems.CHICKEN_SOUP),
                ing(Items.COOKED_CHICKEN), ing(Items.CARROT), ing(ICPMFoodItems.ONION),
                ing(ICPMFoodItems.BOWL_WATER));
        // RecipesMITE:111  vegetableSoup ← potato + carrot + onion + bowlWater
        add(reg, "vegetable_soup", stack(ICPMFoodItems.VEGETABLE_SOUP),
                ing(Items.POTATO), ing(Items.CARROT), ing(ICPMFoodItems.ONION),
                ing(ICPMFoodItems.BOWL_WATER));
        // RecipesMITE:114  creamOfVegetableSoup ← potato + carrot + onion + bowlMilk
        add(reg, "cream_of_vegetable_soup", stack(ICPMFoodItems.CREAM_OF_VEGETABLE_SOUP),
                ing(Items.POTATO), ing(Items.CARROT), ing(ICPMFoodItems.ONION),
                ing(ICPMFoodItems.MILK_BOWL));

        // ── R196 的"一次合成多个"变体（RecipesMITE:76-104 的 for 循环）────────
        // cheese：j 个奶桶 → j 块（j = 1..9），桶在合成后归还
        for (int j = 1; j <= 9; ++j) {
            Ingredient[] buckets = new Ingredient[j];
            for (int k = 0; k < j; ++k) {
                buckets[k] = ing(Items.MILK_BUCKET);
            }
            addKeepingBucket(reg, "cheese_x" + j, stack(ICPMFoodItems.CHEESE, j), Items.MILK_BUCKET, buckets);
        }
        // bowlMilk：1 个奶桶 → j 碗（j = 1..4）
        for (int j = 1; j <= 4; ++j) {
            Ingredient[] bowls = new Ingredient[j];
            for (int k = 0; k < j; ++k) {
                bowls[k] = ing(Items.BOWL);
            }
            addKeepingBucket(reg, "bowl_milk_x" + j, stack(ICPMFoodItems.MILK_BOWL, j),
                    Items.MILK_BUCKET, bowls);
        }
        // bowlWater：1 个水桶 → j 碗（j = 1..4）
        for (int j = 1; j <= 4; ++j) {
            Ingredient[] bowls = new Ingredient[j];
            for (int k = 0; k < j; ++k) {
                bowls[k] = ing(Items.BOWL);
            }
            addKeepingBucket(reg, "bowl_water_x" + j, stack(ICPMFoodItems.BOWL_WATER, j),
                    Items.WATER_BUCKET, bowls);
        }
        // dough：1 个水桶 + j 个面粉 → j 个面团（j = 1..4）
        for (int j = 1; j <= 4; ++j) {
            Ingredient[] flours = new Ingredient[j];
            for (int k = 0; k < j; ++k) {
                flours[k] = ing(ICPMFoodItems.FLOUR);
            }
            addKeepingBucket(reg, "dough_x" + j, stack(ICPMFoodItems.DOUGH, j),
                    Items.WATER_BUCKET, flours);
        }
        // cookie：j 个面团 + j 个巧克力 → 4j 个曲奇（j = 1..4）
        for (int j = 1; j <= 4; ++j) {
            Ingredient[] ins = new Ingredient[j * 2];
            for (int k = 0; k < j; ++k) {
                ins[k] = ing(ICPMFoodItems.DOUGH);
                ins[j + k] = ing(ICPMFoodItems.CHOCOLATE);
            }
            add(reg, "cookie_x" + (j * 4), stack(Items.COOKIE, j * 4), ins);
        }
    }

    private static ItemStack stack(Item item) {
        return new ItemStack(item);
    }

    private static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static Ingredient ing(Item item) {
        return Ingredient.fromItem(item);
    }

    private static Ingredient ing(Item item, int meta) {
        return Ingredient.fromStacks(new ItemStack(item, 1, meta));
    }

    private static void add(IForgeRegistry<IRecipe> reg, String name, ItemStack output, Ingredient... ins) {
        NonNullList<Ingredient> list = NonNullList.create();
        for (Ingredient in : ins) {
            list.add(in);
        }
        ShapelessRecipes recipe = new ShapelessRecipes("icpm.food", output, list);
        recipe.setRegistryName("icpm", name);
        reg.register(recipe);
    }

    /**
     * 「桶 + N 碗 → N 碗液体」专用：合成后把桶还回去（R196 {@code setContainerItem(空桶)} 的等价物）。
     *
     * <p>1.12.2 {@code ItemBucket} 没有 {@code getContainerItem}，直接用 {@link ShapelessRecipes}
     * 会把桶一并消耗掉——那是平台差异，不是 R196 的行为。这里在剩余物里按格补回空桶。
     */
    private static void addKeepingBucket(IForgeRegistry<IRecipe> reg, String name, ItemStack output,
                                         Item bucketItem, Ingredient... ins) {
        NonNullList<Ingredient> list = NonNullList.create();
        for (Ingredient in : ins) {
            list.add(in);
        }
        KeepingBucket recipe = new KeepingBucket("icpm.food", output, list, bucketItem);
        recipe.setRegistryName("icpm", name);
        reg.register(recipe);
    }

    /** 合成完成后把指定材料换成原版空桶。 */
    private static final class KeepingBucket extends ShapelessRecipes {

        private final Item bucketItem;

        KeepingBucket(String group, ItemStack output, NonNullList<Ingredient> ingredients, Item bucketItem) {
            super(group, output, ingredients);
            this.bucketItem = bucketItem;
        }

        @Override
        public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
            NonNullList<ItemStack> result = super.getRemainingItems(inv);
            for (int i = 0; i < result.size(); ++i) {
                ItemStack inSlot = inv.getStackInSlot(i);
                if (!inSlot.isEmpty() && inSlot.getItem() == this.bucketItem) {
                    result.set(i, new ItemStack(Items.BUCKET));
                }
            }
            return result;
        }
    }
}
