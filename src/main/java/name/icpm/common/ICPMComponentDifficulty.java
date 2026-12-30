package name.icpm.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * R196 组件难度表移植（判决源）。
 */
public final class ICPMComponentDifficulty {
    public static final ICPMComponentDifficulty INSTANCE = new ICPMComponentDifficulty();
    private ICPMComponentDifficulty() {}

    /** R196 Material.durability（金属）：按物品 id 前缀判定；非金属返回 -1。 */
    private float metalDurability(String path) {
        if (path.startsWith("copper_") || path.startsWith("silver_") || path.startsWith("gold_")) return 4.0f;
        if (path.startsWith("iron_")) return 8.0f;
        if (path.startsWith("ancient_metal_")) return 16.0f;
        if (path.startsWith("mithril_")) return 64.0f;
        if (path.startsWith("adamantium_")) return 256.0f;
        if (path.startsWith("netherite_")) return 1024.0f;
        return -1.0f;
    }

    /** 高频组件锚点（R196 Item.java 构造时的 setCraftingDifficultyAsComponent）。 */
    private static final Map<String, Float> FIXED_COMPONENTS = new HashMap<>();
    static {
        FIXED_COMPONENTS.put("stick", 25f);
        FIXED_COMPONENTS.put("string", 25f);
        FIXED_COMPONENTS.put("feather", 25f);
        FIXED_COMPONENTS.put("leather", 100f);
        FIXED_COMPONENTS.put("clay_ball", 25f);
        FIXED_COMPONENTS.put("paper", 25f);
        FIXED_COMPONENTS.put("wheat", 25f);
        FIXED_COMPONENTS.put("gunpowder", 25f);
        FIXED_COMPONENTS.put("glowstone_dust", 25f);
        FIXED_COMPONENTS.put("bone", 100f);
        FIXED_COMPONENTS.put("blaze_rod", 200f);
        FIXED_COMPONENTS.put("sugar_cane", 100f);
        // R196 Item.java 其余 setCraftingDifficultyAsComponent 锚点与 1.20.1 同名物料
        FIXED_COMPONENTS.put("flint", 25f);
        FIXED_COMPONENTS.put("coal", 25f);
        FIXED_COMPONENTS.put("charcoal", 25f);
        FIXED_COMPONENTS.put("blaze_powder", 25f);
        FIXED_COMPONENTS.put("bowl", 25f);
        FIXED_COMPONENTS.put("bucket", 25f);
        FIXED_COMPONENTS.put("egg", 25f);
        FIXED_COMPONENTS.put("sugar", 25f);
        FIXED_COMPONENTS.put("bone_meal", 25f);
        FIXED_COMPONENTS.put("wheat_seeds", 25f);
        FIXED_COMPONENTS.put("pumpkin_seeds", 25f);
        FIXED_COMPONENTS.put("melon_seeds", 25f);
        FIXED_COMPONENTS.put("nether_wart", 25f);
        FIXED_COMPONENTS.put("flour", 25f);
        FIXED_COMPONENTS.put("leather_cord", 25f);
        FIXED_COMPONENTS.put("bottle_of_disenchanting", 25f);
        FIXED_COMPONENTS.put("brick", 100f);
        FIXED_COMPONENTS.put("ender_pearl", 100f);
        FIXED_COMPONENTS.put("milk_bucket", 100f);
        FIXED_COMPONENTS.put("nether_star", 100f);
    }

    /** 单个组件的难度（未收录组件返回 0；不可破坏方块返回 -1，与 R196 一致）。 */
    public float componentDifficulty(ItemStack stack) {
        if (stack.isEmpty()) return 0f;
        String path = stack.getItem().builtInRegistryHolder().key().location().getPath();
        Float fixed = FIXED_COMPONENTS.get(path);
        if (fixed != null) return fixed;
        // R196 Item.java:369-380 全材质箭矢
        if (path.endsWith("_arrow")) return 40f;
        // R196 ItemDye.java / Material 各色染料
        if (path.endsWith("_dye")) return 25f;
        float durability = metalDurability(path);
        if (durability > 0f) {
            if (path.endsWith("_ingot")) return durability * 100.0f;
            if (path.endsWith("_nugget")) return durability * 100.0f / 9.0f;
            if (path.endsWith("_block")) return durability * 900.0f;
            return 0f;
        }
        // R196 Block.java:1888 getCraftingDifficultyAsComponent = hardness * 100（<0 表示不可破坏）
        // 放在金属分支之后，避免覆盖既有金属方块口径
        if (stack.getItem() instanceof BlockItem blockItem) {
            try {
                float hardness = blockItem.getBlock().defaultBlockState()
                        .getDestroySpeed(null, BlockPos.ZERO);
                if (hardness < 0f) return -1f;
                return hardness * 100.0f;
            } catch (Exception ignored) {
                return 0f;
            }
        }
        return 0f;
    }

    /** R196 RecipeHelper.addRecipe —— 配方难度 = Σ组件难度（跳过 0 与不可破坏 -1）。 */
    public float sumComponentDifficulty(List<ItemStack> components) {
        float sum = 0f;
        for (ItemStack stack : components) {
            float d = componentDifficulty(stack);
            if (d > 0f) sum += d;
        }
        return sum;
    }
}
