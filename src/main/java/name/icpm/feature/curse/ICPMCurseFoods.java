package name.icpm.feature.curse;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * 诅咒食物分类 —— R196 {@code Item.isAnimalProduct / isPlantProduct / isDrinkable} 语义映射（1.12.2）。
 *
 * <p><b>R196 判决源</b>：Item.java 里每个食物物品以 {@code setPlantProduct()/setAnimalProduct()} 标注；
 * 混合食材（蛋糕、南瓜派、炖菜/汤）**两者都标**（如 Item.java:263 南瓜派 `.setPlantProduct().setAnimalProduct()`），
 * 故这里按 R196 口径把混合物品同时列入两个集合。
 * 饮品 = R196 覆写 {@code isDrinkable} 的物品（药水、容器/碗装饮品）。
 *
 * <p>1.12.2 无 R196 的物品标志，改为按物品注册名白名单（清单据 R196 的标注推导）。
 */
public final class ICPMCurseFoods {

    /** 动物来源（R196 setAnimalProduct） */
    private static final Map<String, Boolean> ANIMAL = new HashMap<>();
    /** 植物来源（R196 setPlantProduct） */
    private static final Map<String, Boolean> PLANT = new HashMap<>();
    /** 饮品（R196 isDrinkable 覆写 + 汤/奶） */
    private static final Map<String, Boolean> DRINK = new HashMap<>();

    static {
        // ---- 动物来源 ----
        String[] animal = {
                "beef", "cooked_beef",
                "porkchop", "cooked_porkchop",
                "chicken", "cooked_chicken",
                "mutton", "cooked_mutton",
                "rabbit", "cooked_rabbit",
                "fish", "cooked_fish",
                "spider_eye",
                "milk_bucket",
                // R196 混合食材：两者都算
                "cake", "pumpkin_pie", "rabbit_stew",
        };
        for (String s : animal) {
            ANIMAL.put("minecraft:" + s, Boolean.TRUE);
        }
        // ---- 植物来源 ----
        String[] plant = {
                "apple", "golden_apple",
                "carrot", "golden_carrot",
                "potato", "baked_potato", "poisonous_potato",
                "beetroot",
                "bread",
                "cookie",
                "melon",
                "sugar",
                "chorus_fruit",
                "brown_mushroom", "red_mushroom",
                // R196 混合食材：两者都算
                "cake", "pumpkin_pie", "rabbit_stew",
                "mushroom_stew", "beetroot_soup",
        };
        for (String s : plant) {
            PLANT.put("minecraft:" + s, Boolean.TRUE);
        }
        // ---- 饮品 ----
        String[] drink = {
                "potion",
                "milk_bucket",
                "mushroom_stew",
                "rabbit_stew",
                "beetroot_soup",
        };
        for (String s : drink) {
            DRINK.put("minecraft:" + s, Boolean.TRUE);
        }
    }

    public ICPMCurseFoods() {
    }

    private static String key(ItemStack stack) {
        Item item = stack.getItem();
        if (item == null) {
            return "";
        }
        // 1.12.2：经注册表反查注册名
        net.minecraft.util.ResourceLocation rl =
                net.minecraft.item.Item.REGISTRY.getNameForObject(item);
        return rl == null ? "" : rl.toString();
    }

    public boolean isAnimalFood(ItemStack stack) {
        return stack != null && !stack.isEmpty() && ANIMAL.containsKey(key(stack));
    }

    public boolean isPlantFood(ItemStack stack) {
        return stack != null && !stack.isEmpty() && PLANT.containsKey(key(stack));
    }

    /** 饮品：显式汤/奶清单，或可饮用的药水（投掷型不算） */
    public boolean isDrink(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        if (DRINK.containsKey(key(stack))) {
            return true;
        }
        return stack.getItem() == Items.POTIONITEM;
    }
}
