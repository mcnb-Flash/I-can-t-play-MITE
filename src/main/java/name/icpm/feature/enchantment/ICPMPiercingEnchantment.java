package name.icpm.feature.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantment.Rarity;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemStack;

/**
 * ICPM 穿刺附魔（piercing）—— 忠实移植 R196 {@code EnchantmentPiercing}。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>{@code Enchantment.java:228}：{@code piercing = new EnchantmentPiercing(92, EnumRarity.rare, 10)}；</li>
 *   <li>{@code EnchantmentPiercing.java}：
 *       <ul>
 *         <li>{@code canEnchantItem}：{@code item.getClass() == ItemPickaxe.class ||
 *             item.getClass() == ItemBattleAxe.class}（<b>精确类比较</b>，不含 ItemAxe）；</li>
 *         <li>名称后缀 {@code "piercing"} → 翻译键 {@code enchantment.piercing}；</li>
 *         <li>稀有度 rare；难度 difficulty = 10；</li>
 *       </ul></li>
 *   <li>{@code Enchantment.getNumLevels()} 基类返回 5 → 穿刺附魔 1~5 级；</li>
 *   <li>{@code Enchantment.getMinEnchantmentLevelsCost(level)}：
 *       {@code max(difficulty − 10, 0) + difficulty × (level − 1) + 1}
 *       → difficulty=10 时即 {@code 10 × (level − 1) + 1}。</li>
 *   <li><b>效果</b>（{@code Damage.applyTargetDefenseModifiers}）：
 *       {@code piercing = Enchantment.piercing.getLevelFraction(被攻击物) × 5.0f}，
 *       {@code effective_protection = max(total_protection − piercing, 0)}，
 *       其中 {@code total_protection = getTotalProtection(source)}
 *       （= 自然防御 + 护甲含附魔 + 药水保护），且该「有效防护」同时用于
 *       「玩家完全免伤」的 20% 判定。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异（口径与取舍，已记录在案）</b>：
 * <ul>
 *   <li>1.12.2 原版<b>没有</b>穿刺附魔 → 本类注册一个真正的 {@link Enchantment}
 *       （{@code icpm:piercing}），因此可被铁砧/附魔台施加、可存进 NBT、
 *       可被 {@code EnchantmentHelper.getEnchantmentLevel} 读回；</li>
 *   <li>R196 的 {@code ItemBattleAxe}（MITE 特有战斧）在 1.12.2 <b>不存在</b>，
 *       且 R196 明确<b>不</b>允许普通 {@code ItemAxe} → 本类只允许
 *       {@link ItemPickaxe}（精确类比较），不扩大范围；</li>
 *   <li>R196 只有 {@code getMinEnchantmentLevelsCost}，<b>无</b> max 公式 →
 *       1.12.2 的 {@code getMaxEnchantability} 沿用平台默认（= min + 5），不覆写；</li>
 *   <li>R196 的 {@code getTranslatedName(Item)} 对斧显示 "Cleaving"（纯显示项）不予移植；</li>
 *   <li>1.12.2 附魔 NBT 存<b>数字 id</b>（{@code short}），由 Forge 的
 *       {@code minecraft:enchantments} 注册表分配 → 本类必须经
 *       {@code RegistryEvent.Register<Enchantment>} 注册后 id 才可用。</li>
 * </ul>
 */
public class ICPMPiercingEnchantment extends Enchantment {

    /** R196 {@code EnchantmentPiercing} 的附魔 id（92），此处仅作记录，实际 id 由注册表分配 */
    public static final int R196_EFFECT_ID = 92;

    /** R196 {@code Enchantment.getNumLevels()} = 5 → 穿刺附魔 1~5 级 */
    public static final int MAX_LEVEL = 5;

    /** R196 {@code EnumRarity.rare} */
    public static final Rarity RARITY = Rarity.RARE;

    /** R196 {@code EnchantmentPiercing(92, EnumRarity.rare, 10)} 的 difficulty = 10 */
    public static final int DIFFICULTY = 10;

    /** R196 {@code Enchantment.piercing.getLevelFraction(...)} × 5.0f 中的系数 5.0f */
    public static final float PIERCING_SCALE = 5.0F;

    public ICPMPiercingEnchantment() {
        super(RARITY, EnumEnchantmentType.DIGGER, new EntityEquipmentSlot[0]);
        this.setRegistryName("icpm", "piercing");
        // R196 的附魔名后缀就是 "piercing"（翻译键 enchantment.piercing），
        // 与材质包 MITE.lang 的 "enchantment.piercing=穿透" 对齐 → 不加命名空间前缀。
        this.setName("piercing");
    }

    /** R196 {@code getNumLevels()} = 5 */
    @Override
    public int getMaxLevel() {
        return MAX_LEVEL;
    }

    /** R196 {@code getMinEnchantmentLevelsCost(level)} = {@code 10 × (level − 1) + 1} */
    @Override
    public int getMinEnchantability(int level) {
        return DIFFICULTY * (level - 1) + 1;
    }

    /**
     * R196 {@code EnchantmentPiercing.canEnchantItem}：只允许镐（R196 另允许 ItemBattleAxe，
     * 该物品 1.12.2 不存在；R196 亦不允许普通 ItemAxe）。
     *
     * <p>1.12.2 的 {@code Enchantment.canApply} 内部即调用本方法，
     * 故铁砧与附魔台都会走这条判定。
     */
    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        return item != null && item.getClass() == ItemPickaxe.class;
    }
}
