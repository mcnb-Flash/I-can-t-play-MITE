package name.icpm.feature.throwable;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistry;

import name.icpm.feature.items.ICPMItems;

/**
 * R196 中用到砖 / 下界砖 / 黏液球的配方（1.12.2 以 {@code icpm:} 物品重挂）。
 *
 * <p><b>判决源</b>：
 * <ul>
 *   <li>{@code CraftingManager.java:75-78}：砖块 ×2 ← 8 砖 + 沙；陶瓦 ← 4 砖；
 *       下界砖块 ×2 ← 8 下界砖 + 灵魂沙；4 砖 ← 陶瓦；</li>
 *   <li>{@code CraftingManager.java:119}：花盆 ← 3 砖；</li>
 *   <li>{@code CraftingManager.java:69-70}：拴绳 ×2 ← 4 线/肌腱 + 1 黏液球；</li>
 *   <li>{@code CraftingManager.java:156}：黏液活塞 ← 黏液球 + 活塞；</li>
 *   <li>{@code RecipesFood.java:24}：岩浆膏 ← 烈焰粉 + 黏液球；</li>
 *   <li>原版 1.12.2 的黏液块/黏液球互转（R196 没有黏液块）保留但改用绿色黏液球，
 *       避免 {@code EntityGelatinousCube} 掉新胶球后黏液块断链。</li>
 * </ul>
 *
 * <p>原版同名配方（{@code brick_block} / {@code flower_pot} / {@code lead} / {@code magma_cream} /
 * {@code sticky_piston} / {@code slime} / {@code slime_ball} / {@code nether_brick} /
 * {@code red_nether_brick}）在 {@code ICPMVanillaRecipeRemover} 里用空配方覆盖掉，
 * 这里用 {@code icpm:} 命名重新注册（与蛋糕 / 曲奇 / 锁甲同一口径）。
 */
public final class ICPMThrowableRecipes {

    private static final String GROUP = "icpm.throwable";

    private ICPMThrowableRecipes() {
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<IRecipe> event) {
        IForgeRegistry<IRecipe> reg = event.getRegistry();

        Ingredient brick = ing(ICPMThrowables.BRICK);
        Ingredient netherBrick = ing(ICPMThrowables.NETHER_BRICK);
        Ingredient greenSphere = ing(ICPMThrowables.GELATINOUS_SPHERE, ItemGelatinousSphere.GREEN);
        Ingredient sand = ing(Item.getItemFromBlock(Blocks.SAND));
        Ingredient soulSand = ing(Item.getItemFromBlock(Blocks.SOUL_SAND));
        Ingredient string = ing(Items.STRING);
        Ingredient sinew = ing(ICPMItems.SINEW);

        // CraftingManager:75 砖块 ×2 ← 8 砖 + 沙
        shaped(reg, "brick_block_from_brick_and_sand",
                stack(Item.getItemFromBlock(Blocks.BRICK_BLOCK), 2),
                rows("###", "#X#", "###"), 'X', sand, '#', brick);
        // CraftingManager:76 陶瓦 ← 4 砖
        shaped(reg, "hardened_clay_from_brick",
                stack(Item.getItemFromBlock(Blocks.HARDENED_CLAY)),
                rows("##", "##"), '#', brick);
        // CraftingManager:78 4 砖 ← 陶瓦
        shaped(reg, "brick_from_hardened_clay", stack(ICPMThrowables.BRICK, 4),
                rows("#"), '#', ing(Item.getItemFromBlock(Blocks.HARDENED_CLAY)));
        // CraftingManager:77 下界砖块 ×2 ← 8 下界砖 + 灵魂沙
        shaped(reg, "nether_brick_block_from_nether_brick_and_soul_sand",
                stack(Item.getItemFromBlock(Blocks.NETHER_BRICK), 2),
                rows("###", "#X#", "###"), 'X', soulSand, '#', netherBrick);
        // CraftingManager:119 花盆 ← 3 砖
        // 注意：1.12.2 的 Item.getItemFromBlock(Blocks.FLOWER_POT) 返回 null（花盆物品是 Items.FLOWER_POT），
        // 用错会让输出变空栈、JEI 报 "Recipe has no output" 且配方静默失效（2026-12-21 生产实测）。
        shaped(reg, "flower_pot_from_brick", stack(Items.FLOWER_POT),
                rows("# #", " # "), '#', brick);
        // CraftingManager:69-70 拴绳 ×2 ← 4 线/肌腱 + 1 黏液球
        shaped(reg, "lead_from_string", stack(Items.LEAD, 2),
                rows("~~ ", "~O ", "  ~"), '~', string, 'O', greenSphere);
        shaped(reg, "lead_from_sinew", stack(Items.LEAD, 2),
                rows("~~ ", "~O ", "  ~"), '~', sinew, 'O', greenSphere);
        // CraftingManager:156 黏液活塞 ← 黏液球 + 活塞
        shaped(reg, "sticky_piston_from_gelatinous_sphere",
                stack(Item.getItemFromBlock(Blocks.STICKY_PISTON)),
                rows("S", "P"), 'S', greenSphere, 'P', ing(Item.getItemFromBlock(Blocks.PISTON)));
        // RecipesFood:24 岩浆膏 ← 烈焰粉 + 黏液球
        shapeless(reg, "magma_cream_from_gelatinous_sphere", stack(Items.MAGMA_CREAM),
                ing(Items.BLAZE_POWDER), greenSphere);
        // 1.12.2 黏液块 / 黏液球互转改用绿色胶质球（R196 无黏液块，属平台衔接）
        shaped(reg, "slime_block_from_gelatinous_sphere",
                stack(Item.getItemFromBlock(Blocks.SLIME_BLOCK)),
                rows("###", "###", "###"), '#', greenSphere);
        shaped(reg, "gelatinous_sphere_from_slime_block",
                stack(ICPMThrowables.GELATINOUS_SPHERE, 9),
                rows("#"), '#', ing(Item.getItemFromBlock(Blocks.SLIME_BLOCK)));
        // 1.12.2 红下界砖（R196 无）：材料同样改为 icpm:netherbrick
        shaped(reg, "red_nether_brick_from_nether_brick",
                stack(Item.getItemFromBlock(Blocks.RED_NETHER_BRICK)),
                rows("NW", "WN"), 'N', netherBrick, 'W', ing(Items.NETHER_WART));
    }

    private static Pattern rows(String... rows) {
        return new Pattern(rows);
    }

    private static Ingredient ing(Item item) {
        return Ingredient.fromItem(item);
    }

    private static Ingredient ing(Item item, int meta) {
        return Ingredient.fromStacks(new ItemStack(item, 1, meta));
    }

    private static ItemStack stack(Item item) {
        return new ItemStack(item);
    }

    private static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    private static void shaped(IForgeRegistry<IRecipe> reg, String name, ItemStack output,
                               Pattern pattern, Object... keys) {
        Map<Character, Ingredient> map = new HashMap<>();
        for (int i = 0; i + 1 < keys.length; i += 2) {
            map.put((Character) keys[i], (Ingredient) keys[i + 1]);
        }
        int width = pattern.rows[0].length();
        int height = pattern.rows.length;
        NonNullList<Ingredient> list = NonNullList.create();
        for (int y = 0; y < height; ++y) {
            for (int x = 0; x < width; ++x) {
                char c = pattern.rows[y].charAt(x);
                list.add(c == ' ' ? Ingredient.EMPTY : map.get(c));
            }
        }
        ShapedRecipes recipe = new ShapedRecipes(GROUP, width, height, list, output);
        recipe.setRegistryName(new ResourceLocation("icpm", name));
        reg.register(recipe);
    }

    private static void shapeless(IForgeRegistry<IRecipe> reg, String name, ItemStack output,
                                  Ingredient... ins) {
        NonNullList<Ingredient> list = NonNullList.create();
        for (Ingredient in : ins) {
            list.add(in);
        }
        ShapelessRecipes recipe = new ShapelessRecipes(GROUP, output, list);
        recipe.setRegistryName(new ResourceLocation("icpm", name));
        reg.register(recipe);
    }

    /** 合成图案行（与 R196 addRecipe 的 pattern 行一一对应，空格表示空位）。 */
    private static final class Pattern {
        final String[] rows;

        Pattern(String[] rows) {
            this.rows = rows;
        }
    }
}
