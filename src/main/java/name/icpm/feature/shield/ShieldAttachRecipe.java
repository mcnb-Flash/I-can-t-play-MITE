package name.icpm.feature.shield;

import com.google.gson.JsonObject;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;
import net.minecraftforge.common.crafting.IRecipeFactory;
import net.minecraftforge.common.crafting.JsonContext;
import net.minecraftforge.registries.IForgeRegistryEntry;

/**
 * ICPM 装盾配方（{@code icpm:shield_attach}）—— 逐条对照 1.21.11 端
 * {@code name.icpm.recipe.ShieldAttachRecipe}。
 *
 * <p><b>1.21.11 口径</b>：将一件 ICPM 工具与一面 {@code minecraft:shield} 合成，
 * 结果 = 同工具（带 SHIELD_ATTACHED 组件，保留原 NBT）；盾牌不消失，**仅消耗 25% 最大耐久**，
 * 作为第二产出返还，可继续使用或再次参与合成（约 4 次后损坏）。
 * 匹配规则（严格）：恰好 2 个非空格子 = 1 件未装盾工具 + 1 面盾，其余必须为空，
 * 其他任何物品都不允许。
 *
 * <p><b>1.12.2 平台差异（记录在案）</b>：
 * <ul>
 *   <li>无 DataComponent → 产物标记走 NBT（{@link ICPMShieldAttach#mark}）;</li>
 *   <li>无 CustomRecipe/第二产出 API → 盾的 25% 耐久返还由
 *       {@link #getRemainingItems(InventoryCrafting)} 实现（配方取出后各格子被替换为剩余物），
 *       这是 1.12.2 配方系统里等价于「第二产出」的标准机制;</li>
 *   <li>1.21.11 的「可装盾工具」= ICPM 自定义工具树（{@code ICPMToolProperties.isICPMTool}）；
 *       1.12.2 树无自定义工具，按 R196「任何 ItemTool 都能格挡」的精神映射原版五类
 *       （剑/镐/斧/锹/锄）;</li>
 *   <li>1.21.11 的「对应等级工作台」门槛在其自定义工作台容器侧；1.12.2 用原版工作台，
 *      无等级门槛（平台差异）。</li>
 * </ul>
 */
public class ShieldAttachRecipe extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {

    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        int toolCount = 0;
        int shieldCount = 0;
        int nonEmpty = 0;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            nonEmpty++;
            Item item = stack.getItem();
            if (item == Items.SHIELD) {
                shieldCount++;
            } else if (isAttachableTool(stack)) {
                toolCount++;
            } else {
                return false; // 其它任何物品都不允许
            }
        }
        // 必须恰好 1 工具 + 1 盾牌，且总非空格子为 2
        return nonEmpty == 2 && toolCount == 1 && shieldCount == 1;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (!stack.isEmpty() && isAttachableTool(stack)) {
                // 工具的副本（保留耐久/附魔）+ 装盾标记
                ItemStack result = stack.copy();
                ICPMShieldAttach.mark(result);
                return result;
            }
        }
        return ItemStack.EMPTY;
    }

    /**
     * 盾牌不消失：仅消耗 25% 最大耐久后作为剩余物返还（约 4 次后损坏消失）。
     * 工具格子返回 EMPTY（工具进产物）。
     */
    @Override
    public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(inv.getSizeInventory(), ItemStack.EMPTY);
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty() || stack.getItem() != Items.SHIELD) {
                continue;
            }
            int max = stack.getMaxDamage();
            int quarter = max / 4;   // 25% 耐久（336/4 = 84，约 4 次损坏）
            ItemStack damagedShield = stack.copy();
            int nextDamage = damagedShield.getItemDamage() + quarter;
            if (nextDamage < max) {
                damagedShield.setItemDamage(nextDamage);
                remaining.set(i, damagedShield);
            }
            // nextDamage >= max → 该次合成后盾损坏，不返还（EMPTY）
        }
        return remaining;
    }

    @Override
    public boolean canFit(int width, int height) {
        return width * height >= 2;
    }

    /** 配方书/JEI 显示的示例产物：带装盾标记的木剑（不参与匹配逻辑）。 */
    @Override
    public ItemStack getRecipeOutput() {
        ItemStack example = new ItemStack(Items.WOODEN_SWORD);
        ICPMShieldAttach.mark(example);
        return example;
    }

    /** 可装盾工具 = 原版五类工具且尚未装盾（R196「任何 ItemTool 都能格挡」的 1.12.2 映射）。 */
    public static boolean isAttachableTool(ItemStack stack) {
        if (stack == null || stack.isEmpty() || ICPMShieldAttach.has(stack)) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof ItemSword || item instanceof ItemTool || item instanceof ItemHoe;
    }

    /** JSON 工厂（{@code {"type": "icpm:shield_attach"}}），与 1.21.11 的 Serializer 同构。 */
    public static class Serializer implements IRecipeFactory {
        @Override
        public IRecipe parse(JsonContext context, JsonObject json) {
            return new ShieldAttachRecipe();
        }
    }
}
