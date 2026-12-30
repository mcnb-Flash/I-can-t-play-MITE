package name.icpm.feature.armor;

import net.minecraft.init.Enchantments;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;

/**
 * ICPM 护甲值替换（R196 线性减伤体系，忠实移植）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>{@code ItemArmor.getMaterialProtection()}：leather=2、rusted_iron=6、copper=7、silver=7、
 *       gold=6、iron/ancient_metal=8、mithril=9、adamantium=10；<b>锁甲 −2</b>；</li>
 *   <li>{@code ItemArmor.getMultipliedProtection(stack)}：
 *       {@code (部件数 × 材质保护) ÷ 24}，若带 protection 附魔再
 *       {@code += 原值 × 附魔等级比例 × 0.5}；</li>
 *   <li>{@code ItemArmor.getDamageFactor(stack, owner)}：非玩家穿戴 → 0.5；
 *       玩家且耐久只剩最后 1 点 → 0；否则 {@code clamp(2 − 损伤/最大 × 2, ≤1)}；</li>
 *   <li>{@code ItemArmor.getTotalArmorProtection(armors, source, include_enchantments, owner)}：
 *       逐件累加 {@code getProtectionAfterDamageFactor}，另加
 *       {@code EnchantmentProtection.getTotalProtectionOfEnchantments}；</li>
 *   <li>{@code EntityLivingBase.getTotalProtectionOfPotionEffects(source)}：
 *       抗性 +(amp+1)×5；火抗 + 火伤 +(amp+1)×5；</li>
 *   <li>{@code Damage.applyTargetDefenseModifiers}：最终
 *       {@code max(amount − 有效防护, 1)}；玩家且有效防护 ≥ 伤害时，
 *       按 {@code (有效防护 − 伤害)+1} 次 20% 判定给出「完全免伤」；
 *       其中有效防护 = {@code max(total_protection − piercing, 0)}，
 *       {@code piercing = Enchantment.piercing.getLevelFraction(被攻击物) × 5.0f}
 *       （见 {@link ICPMPiercingHooks}）；</li>
 *   <li>{@code EntityLivingBase.getNaturalDefense(source)}：基类返回 0（R196 无自然防御基线）。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异与实现口径</b>：
 * <ul>
 *   <li>1.12.2 的护甲减伤在 {@code EntityLivingBase.applyArmorCalculations(DamageSource, float)F}
 *       内走静态 {@code CombatRules.getDamageAfterAbsorb}（原版<b>百分比曲线</b>），
 *       与 R196 的<b>线性减法</b>完全不同 → 本类用 RETURN_MODIFY 整体接管该方法；</li>
 *   <li>1.12.2 的抗性药水是<b>百分比</b>减免（{@code applyPotionDamageCalculations}），
 *       R196 是<b>平面</b>防护（+(amp+1)×5，已并入总防护）→ 同时中和原版百分比，避免重复减免
 *       （与 1.20.1 端 {@code icpm$undoVanillaResistance} 同思路）；</li>
 *   <li>1.12.2 无 R196 的秘银/精金/铜/银等材质 → 材质保护按
 *       <b>皮革=2、金=6、铁=8、锁甲=8−2=6、钻石视作铁=8</b> 映射（钻石是 MITE 没有的材质）；</li>
 *   <li>R196 的「穿刺附魔(piercing)」在 1.12.2 以自定义附魔
 *       {@code icpm:piercing} 落地（见 {@link name.icpm.feature.enchantment.ICPMEnchantments}
 *       与 {@link ICPMPiercingHooks}），R196 允许的物品类别按其精确类判定
 *       （只允许镐；R196 另允许的 ItemBattleAxe 在 1.12.2 不存在）；</li>
 * </ul>
 */
public final class ICPMArmorValueHooks {

    /** R196：四个护甲槽（顺序与 R196 getWornItems 一致） */
    private static final EntityEquipmentSlot[] ARMOR_SLOTS = {
            EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST,
            EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET
    };

    /** R196：伤害减免下限（max(amount − 防护, 1)） */
    public static final float MIN_DAMAGE = 1.0F;

    private ICPMArmorValueHooks() {
    }

    // ---------------------------------------------------------------- 材质 / 部件

    /**
     * R196 {@code ItemArmor.getMaterialProtection()} 的 1.12.2 映射。
     * 锁甲在 R196 是「材质保护 −2」（铁 8 → 6）；钻石是 MITE 没有的材质，视作铁 = 8。
     */
    public static int getMaterialProtection(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        Item item = stack.getItem();
        // icpm 自建护甲（铜/银/古金属/秘银/艾德曼/锈铁的板甲与锁甲）自报 R196 值。
        // 没有这一支的话，下面那张表只认原版物品 → 自建护甲全部命中 return 0，
        // 也就是「穿了等于没穿」（2026-11-07 修）。
        if (item instanceof ICPMR196Armor) {
            return ((ICPMR196Armor) item).r196MaterialProtection();
        }
        if (isOneOf(item, Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS, Items.LEATHER_BOOTS)) {
            return 2;
        }
        if (isOneOf(item, Items.GOLDEN_HELMET, Items.GOLDEN_CHESTPLATE, Items.GOLDEN_LEGGINGS, Items.GOLDEN_BOOTS)) {
            return 6;
        }
        if (isOneOf(item, Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS)) {
            return 8;
        }
        if (isOneOf(item, Items.CHAINMAIL_HELMET, Items.CHAINMAIL_CHESTPLATE,
                Items.CHAINMAIL_LEGGINGS, Items.CHAINMAIL_BOOTS)) {
            return 6;   // 锁甲：8 − 2
        }
        if (isOneOf(item, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS)) {
            return 8;   // MITE 无钻石材质 → 视作铁
        }
        return 0;
    }

    /** R196 {@code getNumComponentsForDurability()}：头盔 5 / 胸甲 8 / 护腿 7 / 靴子 4 */
    public static int getNumComponents(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        Item item = stack.getItem();
        if (item instanceof ICPMR196Armor) {
            return ((ICPMR196Armor) item).r196NumComponents();
        }
        if (isOneOf(item, Items.LEATHER_HELMET, Items.GOLDEN_HELMET, Items.IRON_HELMET,
                Items.DIAMOND_HELMET, Items.CHAINMAIL_HELMET)) {
            return 5;
        }
        if (isOneOf(item, Items.LEATHER_CHESTPLATE, Items.GOLDEN_CHESTPLATE, Items.IRON_CHESTPLATE,
                Items.DIAMOND_CHESTPLATE, Items.CHAINMAIL_CHESTPLATE)) {
            return 8;
        }
        if (isOneOf(item, Items.LEATHER_LEGGINGS, Items.GOLDEN_LEGGINGS, Items.IRON_LEGGINGS,
                Items.DIAMOND_LEGGINGS, Items.CHAINMAIL_LEGGINGS)) {
            return 7;
        }
        if (isOneOf(item, Items.LEATHER_BOOTS, Items.GOLDEN_BOOTS, Items.IRON_BOOTS,
                Items.DIAMOND_BOOTS, Items.CHAINMAIL_BOOTS)) {
            return 4;
        }
        return 0;
    }

    // ---------------------------------------------------------------- 单件计算

    /** R196 {@code ItemArmor.getMultipliedProtection(stack)}（含 protection 附魔） */
    public static float getMultipliedProtection(ItemStack stack) {
        float protection = (float) (getNumComponents(stack) * getMaterialProtection(stack)) / 24.0F;
        int level = EnchantmentHelper.getEnchantmentLevel(Enchantments.PROTECTION, stack);
        if (level > 0) {
            float fraction = (float) level / (float) Enchantments.PROTECTION.getMaxLevel();
            protection += protection * fraction * 0.5F;
        }
        return protection;
    }

    /** R196 {@code ItemArmor.getDamageFactor(stack, owner)} */
    public static float getDamageFactor(ItemStack stack, EntityLivingBase owner) {
        if (stack == null || stack.isEmpty()) {
            return 0.0F;
        }
        if (owner != null && !(owner instanceof EntityPlayer)) {
            return 0.5F;   // 非玩家穿戴：护甲只发挥一半
        }
        int maxDamage = stack.getMaxDamage();
        if (owner instanceof EntityPlayer && maxDamage > 1 && stack.getItemDamage() >= maxDamage - 1) {
            return 0.0F;   // 只剩最后 1 点耐久 → 完全失效
        }
        float factor = 2.0F - (float) stack.getItemDamage() / (float) maxDamage * 2.0F;
        return factor > 1.0F ? 1.0F : factor;
    }

    /** R196 {@code ItemArmor.getProtectionAfterDamageFactor(stack, owner)} */
    public static float getProtectionAfterDamageFactor(ItemStack stack, EntityLivingBase owner) {
        return getMultipliedProtection(stack) * getDamageFactor(stack, owner);
    }

    // ---------------------------------------------------------------- 汇总

    /** R196 {@code ItemArmor.getTotalArmorProtection(armors, source, include_enchantments, owner)} */
    public static float getTotalArmorProtection(EntityLivingBase owner, DamageSource source) {
        return getTotalArmorProtection(owner, source, true);
    }

    /**
     * R196 {@code ItemArmor.getTotalArmorProtection(armors, source, include_enchantments, owner)}。
     *
     * @param includeEnchantments R196 的 include_enchantments 开关：false = 只算护甲本体
     *                             （护甲耐久分摊用的正是这一档，见
     *                             {@link ICPMArmorDurabilityHooks}）
     */
    public static float getTotalArmorProtection(EntityLivingBase owner, DamageSource source,
                                                boolean includeEnchantments) {
        float total = 0.0F;
        if (source != null && source.isUnblockable()) {
            return total;
        }
        if (source == null || !(source.isUnblockable() || source.isDamageAbsolute())) {
            for (EntityEquipmentSlot slot : ARMOR_SLOTS) {
                ItemStack stack = owner.getItemStackFromSlot(slot);
                if (stack == null || stack.isEmpty()) {
                    continue;
                }
                if (!(stack.getItem() instanceof ItemArmor)) {
                    continue;
                }
                total += getProtectionAfterDamageFactor(stack, owner);
            }
        }
        if (includeEnchantments) {
            total += getTotalProtectionOfEnchantments(owner, source);
        }
        return total;
    }

    /**
     * R196 {@code EnchantmentProtection.getTotalProtectionOfEnchantments(armors, source, owner)}：
     * 火抗 / 缓降 / 爆炸抗 / 弹射抗 逐件按等级比例折算；
     * 缓降(featherFalling)命中时 R196 直接 <b>返回</b> 15×比例×耐久因子（覆盖其它附魔）。
     */
    public static float getTotalProtectionOfEnchantments(EntityLivingBase owner, DamageSource source) {
        if (source != null && source.isUnblockable()) {
            return 0.0F;
        }
        float total = 0.0F;
        for (EntityEquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = owner.getItemStackFromSlot(slot);
            if (stack == null || stack.isEmpty() || !(stack.getItem() instanceof ItemArmor)) {
                continue;
            }
            // 缓降：R196 命中即返回 15 × 比例 × 耐久因子
            int feather = EnchantmentHelper.getEnchantmentLevel(Enchantments.FEATHER_FALLING, stack);
            if (feather > 0 && isFallDamage(source)) {
                float fraction = (float) feather / (float) Enchantments.FEATHER_FALLING.getMaxLevel();
                return 15.0F * fraction * getDamageFactor(stack, owner);
            }
            // 火抗：仅火伤
            int fire = EnchantmentHelper.getEnchantmentLevel(Enchantments.FIRE_PROTECTION, stack);
            if (fire > 0 && isFireDamage(source)) {
                total += getProtectionAfterDamageFactor(stack, owner)
                        * ((float) fire / (float) Enchantments.FIRE_PROTECTION.getMaxLevel());
            }
            // 爆炸抗：仅爆炸伤
            int blast = EnchantmentHelper.getEnchantmentLevel(Enchantments.BLAST_PROTECTION, stack);
            if (blast > 0 && isExplosionDamage(source)) {
                total += getProtectionAfterDamageFactor(stack, owner)
                        * ((float) blast / (float) Enchantments.BLAST_PROTECTION.getMaxLevel());
            }
            // 弹射抗：仅弹射伤
            int proj = EnchantmentHelper.getEnchantmentLevel(Enchantments.PROJECTILE_PROTECTION, stack);
            if (proj > 0 && isProjectileDamage(source)) {
                total += getProtectionAfterDamageFactor(stack, owner)
                        * ((float) proj / (float) Enchantments.PROJECTILE_PROTECTION.getMaxLevel());
            }
        }
        return total;
    }

    /** R196 {@code EntityLivingBase.getTotalProtectionOfPotionEffects(source)} */
    public static float getTotalProtectionOfPotionEffects(EntityLivingBase owner, DamageSource source) {
        if (source != null && source.isDamageAbsolute()) {
            return 0.0F;
        }
        float total = 0.0F;
        net.minecraft.potion.PotionEffect resistance = owner.getActivePotionEffect(net.minecraft.init.MobEffects.RESISTANCE);
        if (resistance != null) {
            total += (float) (resistance.getAmplifier() + 1) * 5.0F;
        }
        net.minecraft.potion.PotionEffect fireRes = owner.getActivePotionEffect(net.minecraft.init.MobEffects.FIRE_RESISTANCE);
        if (fireRes != null && isFireDamage(source)) {
            total += (float) (fireRes.getAmplifier() + 1) * 5.0F;
        }
        return total;
    }

    /** R196 {@code EntityLivingBase.getTotalProtection(source)}（自然防御基线为 0） */
    public static float getTotalProtection(EntityLivingBase owner, DamageSource source) {
        float total = 0.0F;   // R196 getNaturalDefense 基类返回 0
        // 各生物覆写的 getNaturalDefense(source) 由 ICPMNaturalDefense 承载
        // （此前只硬编码了 EntityInfernalCreeper，EntityMiteMagmaCube 的尺寸×2 因此一直没计入，
        //  2026-11-07 改为统一接口时一并接上）。
        if (owner instanceof ICPMNaturalDefense) {
            total += ((ICPMNaturalDefense) owner).getNaturalDefenseBonus(source);
        }
        total += getTotalArmorProtection(owner, source);
        total += getTotalProtectionOfPotionEffects(owner, source);
        return total;
    }

    // ---------------------------------------------------------------- 钩子

    /**
     * 按 R196 计算最终承伤（mixin 与 ASM 两条注入路径共用）。
     *
     * @param self   承伤实体
     * @param source 伤害源
     * @param amount 原伤害
     * @return R196 线性减法后的伤害（{@code max(amount − 总防护, 1)}，命中完全免伤判定时为 0）
     */
    public static float computeR196Damage(EntityLivingBase self, DamageSource source, float amount) {
        if (self == null || amount <= 0.0F) {
            return amount;
        }
        if (source != null && source.isDamageAbsolute()) {
            return amount;   // R196：绝对伤害不受防护
        }
        float protection = getTotalProtection(self, source);
        // R196（Damage.applyTargetDefenseModifiers）：
        //   float piercing = Enchantment.piercing.getLevelFraction(被攻击物) * 5.0f;
        //   float effective_protection = Math.max(total_protection - piercing, 0.0f);
        // 之后「玩家完全免伤」的 20% 判定与最终伤害都基于 effective_protection。
        float piercing = ICPMPiercingHooks.getPiercingPoints(source);
        float effectiveProtection = Math.max(protection - piercing, 0.0F);
        float reduced = Math.max(amount - effectiveProtection, MIN_DAMAGE);
        // R196：玩家且有效防护 ≥ 伤害 → 按 (防护 − 伤害)+1 次 20% 判定给出完全免伤
        if (self instanceof EntityPlayer && effectiveProtection >= amount) {
            int delta = (int) (effectiveProtection - amount);
            for (int i = -1; i < delta; i++) {
                if (self.getRNG().nextFloat() < 0.2F) {
                    return 0.0F;
                }
            }
        }
        return reduced;
    }

    /**
     * 钩子（RETURN_MODIFY，注入 {@code EntityLivingBase.applyArmorCalculations(DamageSource, float)}）：
     * 用 R196 的<b>线性减法</b>整体替换原版百分比曲线。
     * 签名 = {@code (实例, 原返回值, 原参数...)}。
     */
    public static float onApplyArmorCalculations(EntityLivingBase self, float original,
                                                 DamageSource source, float amount) {
        return computeR196Damage(self, source, amount);
    }

    /**
     * 钩子（RETURN_MODIFY，注入 {@code EntityLivingBase.applyPotionDamageCalculations(DamageSource, float)}）：
     * 中和原版抗性<b>百分比</b>减免 —— R196 的抗性是平面防护（已并入总防护），二者不可叠加。
     */
    public static float onApplyPotionDamageCalculations(EntityLivingBase self, float original,
                                                        DamageSource source, float amount) {
        return amount;
    }

    // ---------------------------------------------------------------- 工具

    private static boolean isOneOf(Item item, Item... candidates) {
        for (Item c : candidates) {
            if (item == c) {
                return true;
            }
        }
        return false;
    }

    private static boolean isFireDamage(DamageSource source) {
        return source != null && source.isFireDamage();
    }

    private static boolean isFallDamage(DamageSource source) {
        return source == DamageSource.FALL;
    }

    private static boolean isExplosionDamage(DamageSource source) {
        if (source == null) {
            return false;
        }
        String type = source.getDamageType();
        return "explosion".equals(type) || "explosionSecond".equals(type);
    }

    private static boolean isProjectileDamage(DamageSource source) {
        if (source == null) {
            return false;
        }
        String type = source.getDamageType();
        return "arrow".equals(type) || "shot".equals(type);
    }
}
