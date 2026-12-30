package name.icpm.feature.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantment.Rarity;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/**
 * ICPM 饵钓 附魔（fishing_fortune）—— 忠实移植 R196 EnchantmentFishingFortune。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>Enchantment.java: fishing_fortune = new EnchantmentFishingFortune(81, common, 10);</li>
 *   <li>EnchantmentFishingFortune.java：名称后缀 "fishing_fortune"（翻译键 enchantment.fishing_fortune）；
 *       稀有度 common；difficulty = 10；
 *       最大等级 = 5（基类 getNumLevels() 返回 5）。</li>
 *   <li>Enchantment.getMinEnchantmentLevelsCost(level) = max(difficulty-10,0) + difficulty*(level-1) + 1
 *       -> difficulty=10 时即 10*(level-1)+1。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异（口径与取舍，已记录在案）</b>：
 * <ul>
 *   <li>1.12.2 原版无此附魔 -> 注册真正 Enchantment（icpm:fishing_fortune），可被铁砧/附魔台施加、存进 NBT、
 *       被 EnchantmentHelper.getEnchantmentLevel 读回；</li>
 *   <li>canApply 忠实复刻 R196 canEnchantItem（return item instanceof net.minecraft.item.ItemFishingRod;）；</li>
 *   <li>1.12.2 附魔 NBT 存数字 id（short），由 Forge 注册表分配 -> 本类须经
 *       RegistryEvent.Register<Enchantment> 注册后 id 才可用；</li>
 *   <li>R196 只有 getMinEnchantmentLevelsCost，无 max 公式 -> 1.12.2 getMaxEnchantability 沿用平台默认，不覆写。</li>
 * </ul>
 */
public class ICPMFishingFortuneEnchantment extends Enchantment {

    /** R196 EnchantmentFishingFortune 的附魔 id（81），仅作记录，实际 id 由注册表分配 */
    public static final int R196_EFFECT_ID = 81;

    /** R196 最大等级 = 5 */
    public static final int MAX_LEVEL = 5;

    /** R196 稀有度 COMMON */
    public static final Rarity RARITY = Rarity.COMMON;

    /** R196 difficulty = 10 */
    public static final int DIFFICULTY = 10;

    public ICPMFishingFortuneEnchantment() {
        super(RARITY, EnumEnchantmentType.FISHING_ROD, new EntityEquipmentSlot[]{EntityEquipmentSlot.MAINHAND});
        this.setRegistryName("icpm", "fishing_fortune");
        this.setName("fishing_fortune");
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
        return item instanceof net.minecraft.item.ItemFishingRod;
    }
}
