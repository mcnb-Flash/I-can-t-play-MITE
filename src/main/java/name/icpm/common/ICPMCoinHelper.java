package name.icpm.common;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * ICPM 金属币辅助类（1.6.4 ItemCoin 移植；Forge 1.20.1，纯 Java）。
 *
 * <p>规则：金属粒在对应等级工作台上合成金属币（耗经验）；金属币可在背包 2×2 分解为金属粒
 * （返还经验，支持多重分解）。由 Kotlin 版本 {@code ICPMCoinHelper.kt} 迁移而来，API 表面保持一致
 * （{@link #INSTANCE} 单例），调用方无需改动。
 */
public final class ICPMCoinHelper {

    public static final ICPMCoinHelper INSTANCE = new ICPMCoinHelper();

    private ICPMCoinHelper() {
    }

    private String nuggetIdForCoin(String coinId) {
        switch (coinId) {
            case "copper_coin":
                return "minecraft:copper_nugget";
            case "silver_coin":
                return "icpm:silver_nugget";
            case "gold_coin":
                return "minecraft:gold_nugget";
            case "ancient_metal_coin":
                return "icpm:ancient_metal_nugget";
            case "mithril_coin":
                return "icpm:mithril_nugget";
            case "adamantium_coin":
                return "icpm:adamantium_nugget";
            default:
                return null;
        }
    }

    private String coinIdForNugget(String nuggetId) {
        switch (nuggetId) {
            case "minecraft:copper_nugget":
                return "copper_coin";
            case "icpm:silver_nugget":
                return "silver_coin";
            case "minecraft:gold_nugget":
                return "gold_coin";
            case "icpm:ancient_metal_nugget":
                return "ancient_metal_coin";
            case "icpm:mithril_nugget":
                return "mithril_coin";
            case "icpm:adamantium_nugget":
                return "adamantium_coin";
            default:
                return null;
        }
    }

    /** 该币合成所需 / 分解返还的经验值（R196 ItemCoin.getExperienceValue） */
    public int xpForCoin(String coinId) {
        switch (coinId) {
            case "copper_coin":
                return 5;
            case "silver_coin":
                return 25;
            case "gold_coin":
                return 100;
            case "ancient_metal_coin":
                return 500;
            case "mithril_coin":
                return 2500;
            case "adamantium_coin":
                return 10000;
            default:
                return 0;
        }
    }

    /** 判断一个物品是否是 ICPM 金属币 */
    public boolean isCoin(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return "icpm".equals(id.getNamespace()) && xpForCoin(id.getPath()) > 0;
    }

    /** 获取币对应的金属粒物品（无则返回 null） */
    public Item nuggetForCoin(ItemStack coin) {
        if (coin.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(coin.getItem());
        String nuggetId = nuggetIdForCoin(id.getPath());
        if (nuggetId == null) {
            return null;
        }
        ResourceLocation rl = ResourceLocation.tryParse(nuggetId);
        if (rl == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.get(rl);
    }

    /** 获取粒对应的币物品（无则返回 null） */
    public Item coinForNugget(ItemStack nugget) {
        if (nugget.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(nugget.getItem());
        String path = id.getNamespace() + ":" + id.getPath();
        String coinId = coinIdForNugget(path);
        if (coinId == null) {
            return null;
        }
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("icpm", coinId));
    }

    /** 工作台合成币所需的等级（铜 / 银 / 金硬币同级 tier 1） */
    public int workbenchTierForCoin(String coinId) {
        switch (coinId) {
            case "copper_coin":
            case "silver_coin":
            case "gold_coin":
                return 1;
            case "iron_coin":
                return 3;
            case "ancient_metal_coin":
                return 4;
            case "mithril_coin":
                return 5;
            case "adamantium_coin":
                return 6;
            default:
                return 0;
        }
    }

    /** 从 ItemStack 取对应币的经验值（0 = 非币） */
    public int xpForCoinByItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (!"icpm".equals(id.getNamespace())) {
            return 0;
        }
        return xpForCoin(id.getPath());
    }
}
