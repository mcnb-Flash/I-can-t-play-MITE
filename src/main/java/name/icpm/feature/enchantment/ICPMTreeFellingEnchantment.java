package name.icpm.feature.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantment.Rarity;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/**
 * ICPM 砍树 附魔（tree_felling）—— 忠实移植 R196 EnchantmentTreeFelling。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>Enchantment.java: tree_felling = new EnchantmentTreeFelling(83, uncommon, 10);</li>
 *   <li>EnchantmentTreeFelling.java：名称后缀 "tree_felling"（翻译键 enchantment.tree_felling）；
 *       稀有度 uncommon；difficulty = 10；
 *       最大等级 = 5（基类 getNumLevels() 返回 5）。</li>
 *   <li>Enchantment.getMinEnchantmentLevelsCost(level) = max(difficulty-10,0) + difficulty*(level-1) + 1
 *       -> difficulty=10 时即 10*(level-1)+1。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异（口径与取舍，已记录在案）</b>：
 * <ul>
 *   <li>1.12.2 原版无此附魔 -> 注册真正 Enchantment（icpm:tree_felling），可被铁砧/附魔台施加、存进 NBT、
 *       被 EnchantmentHelper.getEnchantmentLevel 读回；</li>
 *   <li>canApply 忠实复刻 R196 canEnchantItem（R196: ItemAxe && !ItemHatchet (hatchet absent)）；</li>
 *   <li>1.12.2 附魔 NBT 存数字 id（short），由 Forge 注册表分配 -> 本类须经
 *       RegistryEvent.Register<Enchantment> 注册后 id 才可用；</li>
 *   <li>R196 只有 getMinEnchantmentLevelsCost，无 max 公式 -> 1.12.2 getMaxEnchantability 沿用平台默认，不覆写。</li>
 * </ul>
 */
public class ICPMTreeFellingEnchantment extends Enchantment {

    /** R196 EnchantmentTreeFelling 的附魔 id（83），仅作记录，实际 id 由注册表分配 */
    public static final int R196_EFFECT_ID = 83;

    /** R196 最大等级 = 5 */
    public static final int MAX_LEVEL = 5;

    /** R196 稀有度 UNCOMMON */
    public static final Rarity RARITY = Rarity.UNCOMMON;

    /** R196 difficulty = 10 */
    public static final int DIFFICULTY = 10;

    public ICPMTreeFellingEnchantment() {
        super(RARITY, EnumEnchantmentType.DIGGER, new EntityEquipmentSlot[]{EntityEquipmentSlot.MAINHAND});
        this.setRegistryName("icpm", "tree_felling");
        this.setName("tree_felling");
    }

    /** R196 最大等级 = 5 */
    @Override
    public int getMaxLevel() {
        return MAX_LEVEL;
    }

    /** R196 getMinEnchantmentLevelsCost(level) = 10*(level-1)+1 */
    @Override
    public int getMinEnchantability(int level) {
        return DIFFICULTY * (level - 1) + 1;
    }

    @Override
    public boolean canApply(ItemStack stack) {
        return canEnchant(stack);
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        return canEnchant(stack);
    }

    private boolean canEnchant(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item instanceof net.minecraft.item.ItemAxe;  // R196: ItemAxe && !ItemHatchet (hatchet absent)
    }
}
