package name.icpm.feature.arrow;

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

import name.icpm.ICPM;
import name.icpm.feature.copper.ICPMCopperItems;
import name.icpm.feature.flint.ICPMFlintItems;
import name.icpm.feature.items.ICPMItems;

/**
 * R196 箭与弓配方（{@code RecipesWeapons.java:14,18-21,25}、
 * {@code RecipesMITE.java:24,52}）。
 *
 * <p>职业/箭术技能门槛属死代码，不移植；只取配方形状与产物。
 * 锈铁箭在 R196 中只由普通骷髅掉落与射出，无合成/拆解配方，故此处亦不注册。</p>
 */
public final class ICPMArrowRecipes {

    private static final String GROUP = "icpm.arrow";

    private ICPMArrowRecipes() {
    }

    @SubscribeEvent
    public static void register(RegistryEvent.Register<IRecipe> event) {
        net.minecraftforge.registries.IForgeRegistry<IRecipe> reg = event.getRegistry();
        Ingredient stick = ing(Items.STICK);
        Ingredient feather = ing(Items.FEATHER);
        Ingredient string = ing(Items.STRING);
        Ingredient sinew = ing(ICPMItems.SINEW);

        // RecipesWeapons.java:14：9 种箭，"?","/","F" 三行一列（箭头材料 / 木棍 / 羽毛）
        Item[][] arrowHeads = {
                {ICPMFlintItems.FLINT_CHIP, ICPMArrows.FLINT},
                {ICPMItems.OBSIDIAN_SHARD, ICPMArrows.OBSIDIAN},
                {ICPMCopperItems.COPPER_NUGGET, ICPMArrows.COPPER},
                {ICPMItems.SILVER_NUGGET, ICPMArrows.SILVER},
                {Items.GOLD_NUGGET, ICPMArrows.GOLD},
                {Items.IRON_NUGGET, ICPMArrows.IRON},
                {ICPMItems.MITHRIL_NUGGET, ICPMArrows.MITHRIL},
                {ICPMItems.ADAMANTIUM_NUGGET, ICPMArrows.ADAMANTIUM},
                {ICPMItems.ANCIENT_METAL_NUGGET, ICPMArrows.ANCIENT_METAL},
        };
        for (Item[] pair : arrowHeads) {
            ICPMArrows.Type type = ICPMArrows.getType(pair[1]);
            shaped(reg, "arrow_from_" + type.getName(),
                    new ItemStack(pair[1]), new String[]{"?", "/", "F"},
                    '?', ing(pair[0]), '/', stick, 'F', feather);
            // RecipesMITE.java:24,52：箭拆解回箭头材料（无序）
            shapeless(reg, "arrow_dismantle_" + type.getName(),
                    new ItemStack(pair[0]), new ItemStack(pair[1]));
        }

        // RecipesWeapons.java:19,25：木弓 " #X","# X"," #X"，X=丝线或肌腱
        shaped(reg, "bow_from_string", new ItemStack(Items.BOW),
                new String[]{" #X", "# X", " #X"}, '#', stick, 'X', string);
        shaped(reg, "bow_from_sinew", new ItemStack(Items.BOW),
                new String[]{" #X", "# X", " #X"}, '#', stick, 'X', sinew);
        // RecipesWeapons.java:20：秘银弓 " #X","#IX"," #X"（古金属弓由 gen_mite_recipes.py 的
        // icpm:ancient_metal_bow 提供，同一形状，避免重复注册）
        shaped(reg, "bow_mithril", new ItemStack(ICPMItems.MITHRIL_BOW),
                new String[]{" #X", "#IX", " #X"},
                '#', stick, 'X', string, 'I', ing(ICPMItems.MITHRIL_INGOT));
    }

    private static Ingredient ing(Item item) {
        return item == null ? Ingredient.EMPTY : Ingredient.fromItem(item);
    }

    private static void shaped(net.minecraftforge.registries.IForgeRegistry<IRecipe> reg,
                               String name, ItemStack output, String[] rows, Object... keys) {
        int height = rows.length;
        int width = rows[0].length();
        NonNullList<Ingredient> inputs = NonNullList.withSize(width * height, Ingredient.EMPTY);
        for (int y = 0; y < height; ++y) {
            for (int x = 0; x < width; ++x) {
                char c = rows[y].charAt(x);
                if (c == ' ') {
                    continue;
                }
                for (int k = 0; k < keys.length; k += 2) {
                    if ((Character) keys[k] == c) {
                        inputs.set(y * width + x, (Ingredient) keys[k + 1]);
                        break;
                    }
                }
            }
        }
        ShapedRecipes recipe = new ShapedRecipes(GROUP, width, height, inputs, output);
        recipe.setRegistryName(new ResourceLocation(ICPM.MOD_ID, name));
        reg.register(recipe);
    }

    private static void shapeless(net.minecraftforge.registries.IForgeRegistry<IRecipe> reg,
                                  String name, ItemStack output, ItemStack... inputs) {
        NonNullList<Ingredient> list = NonNullList.create();
        for (ItemStack stack : inputs) {
            list.add(Ingredient.fromStacks(stack));
        }
        ShapelessRecipes recipe = new ShapelessRecipes(GROUP, output, list);
        recipe.setRegistryName(new ResourceLocation(ICPM.MOD_ID, name));
        reg.register(recipe);
    }
}
