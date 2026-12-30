package name.icpm.curse;

import name.icpm.common.PlayerNutritionManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.LingeringPotionItem;
import net.minecraft.world.item.PotionItem;
import net.minecraft.world.item.SplashPotionItem;

import java.util.Set;

/**
 * 诅咒食物分类 —— R196 Item.isAnimalProduct / isPlantProduct / isDrinkable 语义映射（Forge 1.20.1，纯 Java）。
 *
 * <p>动物源：FOOD_NUTRITION 蛋白质 > 0；植物源：植物营养素 > 0；
 * 饮品：显式饮品清单 + 可饮用药水（非喷溅 / 滞留）。由 Kotlin 版本迁移而来，API 表面保持一致。
 */
public final class CurseFoods {

    public static final CurseFoods INSTANCE = new CurseFoods();

    private static final Set<String> DRINKS = Set.of(
            "minecraft:milk_bucket",
            "minecraft:honey_bottle",
            "minecraft:mushroom_stew",
            "minecraft:rabbit_stew",
            "minecraft:beetroot_soup",
            "minecraft:suspicious_stew"
    );

    private CurseFoods() {
    }

    private static String key(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public boolean isAnimalFood(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        int[] n = PlayerNutritionManager.INSTANCE.getFoodNutrition(key(stack));
        return n != null && n[0] > 0;
    }

    public boolean isPlantFood(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        int[] n = PlayerNutritionManager.INSTANCE.getFoodNutrition(key(stack));
        return n != null && n[2] > 0;
    }

    /** 饮品（可喝）：显式汤 / 奶清单或可饮用药水（不含喷溅 / 滞留投掷药）。 */
    public boolean isDrink(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (DRINKS.contains(key(stack))) {
            return true;
        }
        return item instanceof PotionItem
                && !(item instanceof SplashPotionItem)
                && !(item instanceof LingeringPotionItem);
    }
}
