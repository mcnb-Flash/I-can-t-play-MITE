package name.icpm.feature;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.registries.IForgeRegistryEntry;

import java.util.Arrays;
import java.util.List;

/**
 * 废弃原版木/石制品合成表（MITE 科技树：燧石 → 铜 → 进阶金属）。
 *
 * <p>MITE 没有木/石工具层级，玩家起点是燧石工具，再升级到铜与高阶金属。
 * 本类在 {@code RegistryEvent.Register<IRecipe>}（LOWEST 优先级，确保晚于原版注册）
 * 用「同名空配方」覆盖原版木/石工具配方：注册表同名即替换，原版配方被抹除。
 *
 * <p>空配方：{@link EmptyRecipe} 的 {@code matches()} 恒 false、{@code getRecipeOutput()} 返回
 * {@link ItemStack#EMPTY}、{@code isDynamic()} 返回 true（不进入合成书），从而等效于删除。
 */
public final class ICPMVanillaRecipeRemover {

    /** 需废弃的原版配方（registry name，命名空间 minecraft）。 */
    private static final List<String> RECIPES_TO_REMOVE = Arrays.asList(
            // 木制工具
            "wooden_sword", "wooden_shovel", "wooden_pickaxe", "wooden_axe", "wooden_hoe",
            // 石制工具
            "stone_sword", "stone_shovel", "stone_pickaxe", "stone_axe", "stone_hoe",
            // 木制钓鱼竿（MITE 用燧石钓鱼竿替代）
            "fishing_rod",
            // 曲奇与蛋糕：R196 的材料链与本端原版不同（曲奇靠面团+巧克力，蛋糕靠面粉+糖+蛋+牛奶碗），
            // 由 icpm:cookie_from_dough / icpm:cake_from_flour 替代（RecipesMITE.java:70/105）
            "cookie", "cake",
            // 原版锁甲（铁锭合成）：R196 的锁甲一律由「锁链」合成（RecipesArmor），
            // 且 R196 铁锁甲耐久 40/64/56/32，远低于原版 165/240/225/195
            // → 由 icpm:iron_chainmail_* 顶替（贴图仍用原版 chainmail_*）
            "chainmail_helmet", "chainmail_chestplate", "chainmail_leggings", "chainmail_boots",
            // 砖 / 下界砖 / 黏液球：R196 把它们换成了可投掷的 ItemBrick / ItemGelatinousSphere
            // （Item.java:199,204,268），且砖块 / 陶瓦 / 花盆 / 拴绳 / 岩浆膏 / 黏液活塞的配方
            // 改用 MITE 物品与形状（CraftingManager.java:69-78,119,156；RecipesFood.java:24）
            // → 由 ICPMThrowableRecipes 的 icpm:* 配方顶替
            "brick_block", "flower_pot", "lead", "magma_cream", "sticky_piston",
            "slime", "slime_ball", "nether_brick", "red_nether_brick",
            // 箭与弓：R196 用 Item.arrowFlint（燧石箭片+木棍+羽毛）与 3 丝线/肌腱+3 木棍的弓，
            // 原版箭（3 木棍+燧石+羽毛）与弓（5 线+3 木棍）配方由 ICPMArrowRecipes 顶替
            // （RecipesWeapons.java:14,18-21,25；RecipesMITE.java:24,52）
            "arrow", "bow"
    );

    private ICPMVanillaRecipeRemover() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void removeVanillaRecipes(RegistryEvent.Register<IRecipe> event) {
        for (String name : RECIPES_TO_REMOVE) {
            EmptyRecipe recipe = new EmptyRecipe();
            recipe.setRegistryName(new ResourceLocation("minecraft", name));
            event.getRegistry().register(recipe);
        }
    }

    /** 同名空配方：覆盖原版木/石工具配方，使其等效被移除。 */
    public static class EmptyRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {

        @Override
        public boolean matches(InventoryCrafting inv, World world) {
            return false;
        }

        @Override
        public ItemStack getCraftingResult(InventoryCrafting inv) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean canFit(int width, int height) {
            return false;
        }

        @Override
        public ItemStack getRecipeOutput() {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean isDynamic() {
            return true;
        }
    }
}
