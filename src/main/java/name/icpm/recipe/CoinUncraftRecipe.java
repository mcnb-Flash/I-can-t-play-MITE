package name.icpm.recipe;

import name.icpm.ICPMRecipes;
import name.icpm.common.ICPMCoinHelper;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * ICPM 金属币分解配方（1.6.4 ItemCoin 分解，Forge 1.20.1 移植）。
 *
 * <p>匹配规则：合成格中 1~N 个<b>同种</b> ICPM 金属币 → 分解为 N 个对应金属粒；
 * 不允许混合不同币。取走成品时返还经验，由 {@link CoinXpRefundForgeMixin} 在
 * {@code ResultSlot.onTake} 注入读取。
 *
 * <p>1.21(Fabric) 用 DataComponents({@code COIN_XP_COMPONENT}) 存经验，1.20.1 无 DataComponents，
 * 故改用 NBT 整型键 {@link #COIN_XP_TAG} 存于分解产物 ItemStack。
 */
public class CoinUncraftRecipe extends CustomRecipe {

    /** 分解产物上携带"应返还经验"的 NBT 键（替代 1.21 DataComponent）。 */
    public static final String COIN_XP_TAG = "CoinXp";

    public CoinUncraftRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        Item coinItem = null;
        int coinCount = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (!ICPMCoinHelper.INSTANCE.isCoin(stack)) {
                return false;
            }
            if (coinItem == null) {
                coinItem = stack.getItem();
            } else if (coinItem != stack.getItem()) {
                return false; // 混合不同币不允许
            }
            coinCount++;
        }
        return coinCount >= 1;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        Item coinItem = null;
        int coinCount = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (coinItem == null) {
                coinItem = stack.getItem();
            }
            coinCount++;
        }
        if (coinItem == null) {
            return ItemStack.EMPTY;
        }
        Item nugget = ICPMCoinHelper.INSTANCE.nuggetForCoin(new ItemStack(coinItem));
        if (nugget == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = new ItemStack(nugget, coinCount);
        int xp = ICPMCoinHelper.INSTANCE.xpForCoin(
                BuiltInRegistries.ITEM.getKey(coinItem).getPath());
        if (xp > 0) {
            result.getOrCreateTag().putInt(COIN_XP_TAG, xp * coinCount);
        }
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ICPMRecipes.COIN_UNCRAFT.get();
    }

    /** 序列化器：委托 SimpleCraftingRecipeSerializer 处理 JSON/网络（category 自动读写）。 */
    public static class Serializer extends SimpleCraftingRecipeSerializer<CoinUncraftRecipe> {
        public Serializer() {
            super(CoinUncraftRecipe::new);
        }
    }
}
