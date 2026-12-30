package name.icpm.feature.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantment.Rarity;
import net.minecraft.enchantment.EnumEnchantmentType;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;

/**
 * ICPM 自由行动附魔（free_action）—— 忠实移植 R196 {@code EnchantmentFreeAction}。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>{@code Enchantment.java:223}：{@code free_action = new EnchantmentFreeAction(87, EnumRarity.uncommon, 10)}；</li>
 *   <li>{@code EnchantmentFreeAction.java}：
 *       <ul>
 *         <li>{@code getNumLevels()} = <b>4</b>（覆写基类的 5）→ 自由行动附魔 1~4 级；</li>
 *         <li>{@code canEnchantItem(item)} = {@code item instanceof ItemLeggings}
 *             （<b>只允许护腿</b>）；</li>
 *         <li>名称后缀 {@code "free_action"} → 翻译键 {@code enchantment.free_action}；</li>
 *         <li>稀有度 uncommon；难度 difficulty = 10；</li>
 *       </ul></li>
 *   <li>{@code Enchantment.getMinEnchantmentLevelsCost(level)}：
 *       {@code max(difficulty − 10, 0) + difficulty × (level − 1) + 1}
 *       → difficulty=10 时即 {@code 10 × (level − 1) + 1}。</li>
 * </ul>
 *
 * <p><b>效果（两个消费点，均属 R196「类型化抗性」体系）</b>：
 * <ul>
 *   <li><b>减速减免</b>（{@code Potion.applyAttributesModifiersToEntity}）：
 *       当施加 {@code potion.moveSlowdown} 时，
 *       {@code modifier.amount *= (1 − free_action 等级 × 0.8 / getNumLevels())}
 *       —— 4 级时减免上限 80%；</li>
 *   <li><b>麻痹抗性</b>（{@code EntityLivingBase.getResistanceToParalysis()}）：
 *       {@code = getFreeActionModifier(this) × (0.8f / getNumLevels())}
 *       → 4 级时 0.8，用于把「总体速度修正量」整体削弱
 *       （{@code EntityLivingBase:1829}：速度修正为负时
 *       {@code overall_speed_modifier *= (1 − getResistanceToParalysis())}）。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异（口径与取舍，已记录在案）</b>：
 * <ul>
 *   <li>1.12.2 原版<b>没有</b>自由行动附魔 → 本类注册一个真正的 {@link Enchantment}
 *       （{@code icpm:free_action}），因此可被铁砧/附魔台施加、可存进 NBT、
 *       可被 {@code EnchantmentHelper.getEnchantmentLevel} 读回；</li>
 *   <li>R196 的 {@code ItemLeggings} 在 1.12.2 对应 {@link ItemArmor} 的护腿槽
 *       —— 1.12.2 把头盔/胸甲/护腿/靴子合并为 {@link ItemArmor} 一个类，
 *       故按<b>部位</b>判定（仅 LEGS 槽可附），而非按类判定；</li>
 *   <li>R196 只有 {@code getMinEnchantmentLevelsCost}，<b>无</b> max 公式 →
 *       1.12.2 的 {@code getMaxEnchantability} 沿用平台默认（= min + 5），不覆写；</li>
 *   <li>1.12.2 附魔 NBT 存<b>数字 id</b>（{@code short}），由 Forge 的
 *       {@code minecraft:enchantments} 注册表分配 → 本类必须经
 *       {@code RegistryEvent.Register<Enchantment>} 注册后 id 才可用。</li>
 * </ul>
 *
 * @author ICPM
 */
public class ICPMFreeActionEnchantment extends Enchantment {

    /** R196 {@code EnchantmentFreeAction} 的附魔 id（87），此处仅作记录，实际 id 由注册表分配 */
    public static final int R196_EFFECT_ID = 87;

    /** R196 {@code EnchantmentFreeAction.getNumLevels()} = 4 → 自由行动附魔 1~4 级 */
    public static final int MAX_LEVEL = 4;

    /** R196 {@code EnumRarity.uncommon} */
    public static final Rarity RARITY = Rarity.UNCOMMON;

    /** R196 {@code EnchantmentFreeAction(87, EnumRarity.uncommon, 10)} 的 difficulty = 10 */
    public static final int DIFFICULTY = 10;

    /**
     * R196 减速减免公式中的系数 0.8f：
     * {@code modifier.amount *= (1 − 等级 × 0.8f / getNumLevels())}。
     */
    public static final float RESISTANCE_SCALE = 0.8F;

    public ICPMFreeActionEnchantment() {
        // R196：canEnchantItem = item instanceof ItemLeggings（仅护腿）
        // → 1.12.2 用精确对应的 EnumEnchantmentType.ARMOR_LEGS
        //（而非笼统的 ARMOR，后者含头盔/胸甲/靴子）。
        //
        // applicableEquipmentTypes 传 LEGS 槽：1.12.2 的
        // Enchantment.getEntityEquipment 只遍历这个数组，
        // 而 EnchantmentHelper.getMaxEnchantmentLevel(enchantment, entity)
        // 正是走它 → 传 LEGS 才能读到护腿上的附魔等级。
        // R196 读的是 armorInventory（4 件护甲）取最高等级，
        // 但该附魔只能附护腿 → 等价于只看 LEGS 槽。
        super(RARITY, EnumEnchantmentType.ARMOR_LEGS,
                new EntityEquipmentSlot[]{EntityEquipmentSlot.LEGS});
        this.setRegistryName("icpm", "free_action");
        // R196 的附魔名后缀就是 "free_action"（翻译键 enchantment.free_action）
        // → 不加命名空间前缀。
        this.setName("free_action");
    }

    /** R196 {@code getNumLevels()} = 4 */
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
     * R196 {@code EnchantmentFreeAction.canEnchantItem}：只允许护腿。
     *
     * <p>1.12.2 把四种护甲合并为 {@link ItemArmor} 一个类，故按<b>装备部位</b>判定：
     * 只有护腿（{@link EntityEquipmentSlot#LEGS}）可附此附魔。
     * 1.12.2 的 {@code Enchantment.canApply} 内部即调用本方法，
     * 故铁砧与附魔台都会走这条判定。
     */
    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        if (!(item instanceof ItemArmor)) {
            return false;
        }
        // R196：item instanceof ItemLeggings → 仅护腿。
        // 1.12.2 的 ItemArmor 用 public final EntityEquipmentSlot armorType 标注部位
        // → 直接比 LEGGS 槽，比按 armorType 序号更稳（序号与槽位顺序并非逐一对应）。
        return ((ItemArmor) item).armorType == EntityEquipmentSlot.LEGS;
    }
}
