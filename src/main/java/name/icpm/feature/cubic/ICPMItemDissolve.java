package name.icpm.feature.cubic;

import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.init.Items;

/**
 * R196 物品溶解判定（{@code Item.isHarmedByPepsin()} / {@code isHarmedByAcid()}，
 * {@code Item.java:1724-1730}）的 1.12.2 近似。
 *
 * <p><b>为什么是近似</b>：R196 的 {@code Item} 带一份 {@code materials} 列表（每个物品声明自己由
 * 哪些材质组成），判定就是「材质列表里有没有怕胃蛋白酶/怕酸的材质」。1.12.2 完全没有物品材质体系，
 * 只能按物品类与工具/护甲材质名反推。</p>
 *
 * <p><b>映射口径</b>（对齐 R196 的材质语义，不是「越多越好」）：
 * <ul>
 *   <li>怕胃蛋白酶：食物类、皮革类、布/地毯/蛋糕/蛛网材质方块、羽毛。</li>
 *   <li>怕酸：木质/皮革/铁质工具与护甲、木头与植物类方块。</li>
 *   <li>抗酸：石/钻石/金质工具与护甲、岩石矿物类方块——注意 R196 里
 *       <b>金抗酸、铁怕酸</b>，与 1.12.2 的 ToolMaterial 强弱排序无关。</li>
 * </ul>
 *
 * <p>无法区分的（例如 R196 把「面包」判为不怕胃蛋白酶而「肉」判为怕，1.12.2 两者都是
 * {@code ItemFood}）按「怕」处理，偏向让胶质体更积极进食。</p>
 */
public final class ICPMItemDissolve {

    private ICPMItemDissolve() {
    }

    public static boolean isHarmedBy(ItemStack stack, ICPMDissolve.Type type) {
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return type == ICPMDissolve.Type.PEPSIN
                ? isHarmedByPepsin(item, stack)
                : isHarmedByAcid(item, stack);
    }

    private static boolean isHarmedByPepsin(Item item, ItemStack stack) {
        if (item instanceof ItemFood) {
            return true;
        }
        if (item == Items.FEATHER || item == Items.LEATHER
                || item == Items.RABBIT_HIDE || item == Items.ROTTEN_FLESH
                || item == Items.SPIDER_EYE || item == Items.RABBIT_FOOT) {
            return true;
        }
        if (item instanceof ItemArmor) {
            ItemArmor.ArmorMaterial mat = ((ItemArmor) item).getArmorMaterial();
            return mat == ItemArmor.ArmorMaterial.LEATHER;
        }
        if (item instanceof ItemBlock) {
            return isClothLike(((ItemBlock) item).getBlock().getDefaultState());
        }
        return false;
    }

    private static boolean isClothLike(net.minecraft.block.state.IBlockState state) {
        Material m = state.getMaterial();
        return m == Material.CLOTH || m == Material.CARPET || m == Material.CAKE || m == Material.WEB;
    }

    private static boolean isHarmedByAcid(Item item, ItemStack stack) {
        if (item instanceof ItemBlock) {
            return ICPMDissolve.isHarmedByAcid(((ItemBlock) item).getBlock(),
                    ((ItemBlock) item).getBlock().getDefaultState());
        }
        if (item instanceof ItemTool) {
            return isAcidVulnerableToolMaterial(((ItemTool) item).getToolMaterialName());
        }
        if (item instanceof ItemArmor) {
            ItemArmor.ArmorMaterial mat = ((ItemArmor) item).getArmorMaterial();
            // R196：皮革怕酸；铁怕酸；金/钻石抗酸
            return mat == ItemArmor.ArmorMaterial.LEATHER
                    || mat == ItemArmor.ArmorMaterial.IRON
                    || mat == ItemArmor.ArmorMaterial.CHAIN;
        }
        if (item == Items.LEATHER || item == Items.FEATHER
                || item == Items.PAPER || item == Items.BOOK) {
            return true;
        }
        return false;
    }

    /** R196 {@code setMetal(true)} 的金属怕酸、{@code setMetal(false)} 与 rocky 抗酸。 */
    private static boolean isAcidVulnerableToolMaterial(String name) {
        if (name == null) {
            return true;
        }
        // R196：wood 默认怕酸；stone/diamond 是 rocky mineral 抗酸；
        // gold 是 setMetal(false) 抗酸；iron 是 setMetal(true) 怕酸。
        if ("STONE".equals(name) || "DIAMOND".equals(name) || "GOLD".equals(name)) {
            return false;
        }
        return true;
    }
}
