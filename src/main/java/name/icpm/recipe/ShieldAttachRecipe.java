package name.icpm.recipe;

import name.icpm.ICPMRecipes;
import name.icpm.common.ICPMShieldHelper;
import name.icpm.item.ICPMToolProperties;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;

/**
 * ICPM 装盾配方（icpm:shield_attach，Forge 1.20.1 移植）。
 *
 * <p>在对应等级的工作台将一件 ICPM 工具与一面 {@link Items#SHIELD} 合成：
 * 结果 = 同工具（带 NBT 标记 {@code ShieldAttached}，右键可格挡，效果与 R196 相同）。
 * 盾牌不消失，仅消耗部分耐久（沿用 Fabric 端"约 4 次后损坏"语义由工作台取走逻辑处理）。
 *
 * <p>匹配规则（必须严格：恰好 2 个非空格子）：
 *  - 恰好 1 件 ICPM 工具（且尚未装盾）
 *  - 恰好 1 面 minecraft:shield
 *  - 其余格子必须为空
 *
 * <p>Fabric 用 DataComponent {@code SHIELD_ATTACHED}，1.20.1 改用 NBT 布尔键（见 {@link ICPMShieldHelper}）。
 */
public class ShieldAttachRecipe extends CustomRecipe {

    public ShieldAttachRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer container, Level level) {
        int toolCount = 0;
        int shieldCount = 0;
        int nonEmpty = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            nonEmpty++;
            Item item = stack.getItem();
            if (item == Items.SHIELD) {
                shieldCount++;
            } else if (ICPMToolProperties.INSTANCE.isICPMTool(stack) && !ICPMShieldHelper.hasShield(stack)) {
                toolCount++;
            } else {
                return false; // 其它任何物品都不允许
            }
        }
        // 必须恰好 1 工具 + 1 盾牌，且总非空格子为 2
        return nonEmpty == 2 && toolCount == 1 && shieldCount == 1;
    }

    @Override
    public ItemStack assemble(CraftingContainer container, RegistryAccess registryAccess) {
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty() && ICPMToolProperties.INSTANCE.isICPMTool(stack) && !ICPMShieldHelper.hasShield(stack)) {
                ItemStack result = stack.copy();
                ICPMShieldHelper.setShield(result, true);
                return result;
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ICPMRecipes.SHIELD_ATTACH.get();
    }

    /** 序列化器：委托 SimpleCraftingRecipeSerializer 处理 JSON/网络（category 自动读写）。 */
    public static class Serializer extends SimpleCraftingRecipeSerializer<ShieldAttachRecipe> {
        public Serializer() {
            super(ShieldAttachRecipe::new);
        }
    }
}
