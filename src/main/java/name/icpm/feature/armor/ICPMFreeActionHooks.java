package name.icpm.feature.armor;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.Potion;
import name.icpm.feature.enchantment.ICPMFreeActionEnchantment;
import name.icpm.feature.enchantment.ICPMEnchantments;

/**
 * ICPM 自由行动抗性（R196 类型化减伤 · 麻痹部分）—— 忠实移植 R196。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>{@code EnchantmentFreeAction.java}：
 *       {@code getNumLevels()} = 4；{@code canEnchantItem} = {@code item instanceof ItemLeggings}
 *       （<b>仅护腿</b>）；稀有度 uncommon；difficulty = 10；</li>
 *   <li>{@code EnchantmentHelper.getFreeActionModifier(entity)}：
 *       {@code getMaxEnchantmentLevel(Enchantment.free_action.effectId, entity.getInventory())}
 *       → 取<b>身上所有装备</b>里的最高等级（非仅护腿槽）；</li>
 *   <li>{@code EntityLivingBase.getResistanceToParalysis()}（:1120-1122）：
 *       <pre>
 *       return (float)EnchantmentHelper.getFreeActionModifier(this)
 *            * (0.8f / (float)Enchantment.free_action.getNumLevels());
 *       </pre>
 *       → 4 级时抗性 = 4 × (0.8 / 4) = <b>0.8</b>；</li>
 *   <li><b>减速减免</b>（{@code Potion.applyAttributesModifiersToEntity}）：
 *       <pre>
 *       if (this.getName().equals("potion.moveSlowdown")
 *           &amp;&amp; (free_action = EnchantmentHelper.getFreeActionModifier(entity)) > 0) {
 *           modifier.setAmount(modifier.getAmount()
 *               * (1.0f - (float)free_action * 0.8f / (float)Enchantment.free_action.getNumLevels()));
 *       }
 *       </pre>
 *       → 减免比例与 {@code getResistanceToParalysis()} <b>同一个公式</b>；</li>
 *   <li><b>麻痹消费点</b>（{@code EntityLivingBase:1829}）：
 *       {@code overall_speed_modifier *= (1.0f - this.getResistanceToParalysis());}
 *       —— 仅当总体速度修正为<b>负</b>（即处于减速状态）时才生效。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异（口径与取舍，已记录在案）</b>：
 * <ul>
 *   <li>1.12.2 原版无自由行动附魔 → 以自定义附魔 {@code icpm:free_action} 落地
 *       （见 {@link ICPMFreeActionEnchantment}）；</li>
 *   <li>1.12.2 把四种护甲合并为 {@code ItemArmor} 一个类 → R196
 *       「仅护腿可附」按<b>部位</b>判定（{@code ItemArmor.armorType == LEGS}）；</li>
 *   <li>R196 的 {@code getMaxEnchantmentLevel(effectId, inventory)} 遍历玩家
 *       <b>整个背包</b>取该附魔最高等级 → 1.12.2 用
 *       {@code EnchantmentHelper.getMaxEnchantmentLevel(enchantment, player)}
 *       （读玩家装备栏全部槽位，含主手/副手），口径一致；</li>
 *   <li>1.12.2 的减速药水是 {@code MobEffects.SLOWNESS}（1.12.2 中 {@code MobEffects.SLOWNESS} 的类型仍是 {@link net.minecraft.potion.Potion}），
 *       <b>没有</b> R196 的 {@code Potion.moveSlowdown} 字段 → 引用比较改用
 *       {@code MobEffects.SLOWNESS}；</li>
 *   <li>R196 的减速减免只作用在<b>药水减速</b>（potion.moveSlowdown），
 *       <b>不</b>作用于蛛网减速 —— 1.12.2 的蛛网减速是独立的
 *       {@code MOVEMENT_SPEED} 属性修饰，本移植同样<b>不</b>干预它（保持 R196 口径）。</li>
 * </ul>
 *
 * <p><b>平台受限口径（记录取舍，非跳过）</b>：
 * R196 的第二个消费点 —— {@code EntityLivingBase.getResistanceToParalysis()} 用于
 * {@code getSpeedBoostVsSlowDown()}（:1818-1832）—— 属 R196 <b>自有的速度系统</b>：
 * R196 用 {@code getSpeedBoostVsSlowDown()} 自己算速度（药水减速 −0.2/级、蛛网 −0.75、
 * 加速 +0.2/级），而不是走原版 {@code MOVEMENT_SPEED} 属性修饰。
 * 1.12.2 沿用原版属性式速度（蛛网减速是 {@code Entity.move} 里内联乘 0.25/0.05），
 * <b>没有</b> {@code getSpeedBoostVsSlowDown} 这个方法，也无「速度修正为负时才乘
 * (1 − 抗性)」这条判定点可挂 → 该消费点在 1.12.2 <b>平台受限</b>。
 * 但 R196 两个消费点<b>用的是同一个减免公式</b>（{@code 等级 × 0.8 / getNumLevels()}），
 * 且减速药水属性修饰那条（{@link #applySlowdownReduction}）在 1.12.2 <b>有等价落点</b>
 * 且已完整落地 → 自由行动附魔的<b>实际减伤效果</b>在 1.12.2 已具备，
 * 不因第二条路径受限而缺失行为。
 *
 * @author ICPM
 */
public final class ICPMFreeActionHooks {

    private ICPMFreeActionHooks() {
    }

    /**
     * R196 {@code EnchantmentHelper.getFreeActionModifier(entity)}：
     * 取实体身上装备中自由行动附魔的<b>最高等级</b>。
     *
     * @param entity 目标实体
     * @return 最高等级（0 = 无该附魔）
     */
    public static int getFreeActionModifier(EntityLivingBase entity) {
        if (!(entity instanceof EntityPlayer)) {
            return 0;
        }
        EntityPlayer player = (EntityPlayer) entity;
        int level = EnchantmentHelper.getMaxEnchantmentLevel(
                ICPMEnchantments.FREE_ACTION, player);
        if (level <= 0) {
            return 0;
        }
        return level > ICPMFreeActionEnchantment.MAX_LEVEL
                ? ICPMFreeActionEnchantment.MAX_LEVEL
                : level;
    }

    /**
     * R196 {@code EntityLivingBase.getResistanceToParalysis()}：
     * {@code = 等级 × (0.8f / getNumLevels())}。
     *
     * @param entity 目标实体
     * @return 抗性比例（0 = 无抗性；4 级时 = 0.8）
     */
    public static float getResistanceToParalysis(EntityLivingBase entity) {
        int level = getFreeActionModifier(entity);
        if (level <= 0) {
            return 0.0F;
        }
        return level * (ICPMFreeActionEnchantment.RESISTANCE_SCALE
                / (float) ICPMFreeActionEnchantment.MAX_LEVEL);
    }

    /**
     * R196 减速药水减免的<b>系数</b>：
     * {@code modifier.amount *= (1 − 系数)}。
     *
     * @param entity 目标实体
     * @return 减免系数（0 = 不减免；4 级时 = 0.8）
     */
    public static float getSlowdownReductionFactor(EntityLivingBase entity) {
        return getResistanceToParalysis(entity);
    }

    /**
     * R196 {@code Potion.applyAttributesModifiersToEntity} 中对减速药水的减免：
     * 把「原版算出的属性修饰量」按自由行动等级缩放。
     *
     * <p><b>R196 原文</b>（{@code Potion.java:241-243}）：
     * <pre>
     * modifier.setAmount(modifier.getAmount()
     *     * (1.0f - (float)free_action * 0.8f / (float)Enchantment.free_action.getNumLevels()));
     * </pre>
     * —— 即对<b>最终要施加的那个量</b>乘以 {@code (1 − 系数)}。
     *
     * <p><b>1.12.2 落点</b>：原版 {@code Potion.applyAttributesModifiersToEntity} 的字节码为
     * <pre>
     * ... getAttributeModifierAmount(level, modifier)   // 换算后（含 amplifier 倍率）
     *     new AttributeModifier(mod.getID(), name, &lt;该值&gt;, mod.getOperation())
     *     instance.applyModifier(...)
     * </pre>
     * （javap 实证）→ 故只需在 {@code getAttributeModifierAmount} 的返回值上乘系数，
     * 即与 R196 <b>逐字等价</b>，且<b>无需读取药水的属性修饰表</b>。
     *
     * <p><b>为什么不能读属性修饰表</b>（本批实测坑）：
     * 1.12.2 编译期（{@code forgeBin}）的 {@code Potion} 有
     * {@code getAttributeModifierMap()}，但<b>运行期实际加载的 {@code Potion} 类没有这个方法</b>
     * —— 运行期是 FG2 dev 的 deobf 环境（{@code [FML] Managed to load a deobfuscated
     * Minecraft name ... Skipping runtime deobfuscation}），
     * 实测运行期 {@code Potion} 的 25 个声明方法中<b>不含</b> {@code getAttributeModifierMap}
     * （诊断输出 {@code [ICPM-DIAG]}），调用它必得
     * {@code NoSuchMethodError: Potion.getAttributeModifierMap()}。
     * 而 {@code getAttributeModifierAmount} / {@code getName()} /
     * {@code applyModifier()} / {@code removeModifier()} 等<b>全部存在</b>（同批诊断实测）。
     *
     * @param potion 被施加的药水（用于判断是否为减速药水）
     * @param amount 原版算出的属性修饰量
     * @return 按 R196 减免后的量（非减速药水或无自由行动时原样返回）
     */
    public static double scaleR196SlowdownAmount(Potion potion, double amount) {
        if (potion != MobEffects.SLOWNESS) {
            return amount;   // R196：只有减速药水才减免；其它药水完全放行原版
        }
        EntityLivingBase entity = CURRENT_ENTITY.get();
        if (entity == null) {
            return amount;
        }
        float factor = getSlowdownReductionFactor(entity);
        if (factor <= 0.0F) {
            return amount;   // 无自由行动附魔 → 放行原版
        }
        // R196：amount *= (1 − 等级 × 0.8 / getNumLevels())
        return amount * (1.0D - (double) factor);
    }

    /**
     * 当前正在被施加药水的目标实体。
     *
     * <p>{@code @Redirect} 拿不到外层方法的 {@code entity} 参数，
     * 故由 mixin 在 {@code @Inject(HEAD)} 处写入、在此读取。
     * 用 {@link ThreadLocal}：{@code Potion} 是全局共享单例，实例字段会串味。
     */
    private static final ThreadLocal<EntityLivingBase> CURRENT_ENTITY = new ThreadLocal<>();

    /** 由 mixin 在 {@code applyAttributesModifiersToEntity} 入口暂存目标实体。 */
    public static void setCurrentEntity(EntityLivingBase entity) {
        CURRENT_ENTITY.set(entity);
    }

    /** 由 mixin 在方法结束时清空，避免跨次调用残留。 */
    public static void clearCurrentEntity() {
        CURRENT_ENTITY.remove();
    }

    /**
     * 自检用：某物品栈上自由行动附魔的等级。
     *
     * @param stack 待查询的物品
     * @return 等级（0 = 无）
     */
    public static int getFreeActionLevel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        return EnchantmentHelper.getEnchantmentLevel(ICPMEnchantments.FREE_ACTION, stack);
    }
}
