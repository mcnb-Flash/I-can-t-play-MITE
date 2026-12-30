package name.icpm.feature.armor;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import name.icpm.feature.enchantment.ICPMEnchantments;

/**
 * ICPM 穿刺附魔（piercing）—— 忠实移植 R196 {@code Damage.applyTargetDefenseModifiers} 第三段。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，Damage.java:194-234）：
 * <pre>
 * protected float applyTargetDefenseModifiers(EntityLivingBase target, EntityDamageResult result) {
 *     ...
 *     float total_protection = target.getTotalProtection(this.getSource());
 *     float amount_dealt_to_armor = Math.min(target.getProtectionFromArmor(this.getSource(), false), this.amount);
 *     target.tryDamageArmor(this.getSource(), amount_dealt_to_armor, result);
 *     float piercing = Enchantment.piercing.getLevelFraction(this.getItemAttackedWith()) * 5.0f;
 *     float effective_protection = Math.max(total_protection - piercing, 0.0f);
 *     DebugAttack.setPiercing(piercing);
 *     if (target instanceof EntityPlayer &amp;&amp; effective_protection &gt;= this.amount) {
 *         int delta = (int)(effective_protection - this.amount);
 *         for (int i = -1; i &lt; delta; ++i) {
 *             if (!(target.rand.nextFloat() &lt; 0.2f)) continue;
 *             return 0.0f;                       // 完全免伤
 *         }
 *     }
 *     return Math.max(this.amount - effective_protection, 1.0f);
 * }
 * </pre>
 *
 * <p><b>「被攻击物」的取法</b>（R196 {@code DamageSource.getItemAttackedWith()}）：
 * R196 从伤害源的 immediate entity 取：
 * <ul>
 *   <li>{@code EntityThrowable} → 其物品栈；</li>
 *   <li>{@code EntityArrow} → {@code new ItemStack(arrow.item_arrow)}（<b>箭本身</b>，不是弓）；</li>
 *   <li>{@code EntityLivingBase} → 其<b>主手</b>物品（{@code getHeldItemStack()}）。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异与实现口径</b>：
 * <ul>
 *   <li>1.12.2 的 {@code DamageSource.getImmediateSource()} 对
 *       {@code EntityDamageSource} 返回<b>直接攻击者</b>（如玩家），
 *       对 {@code EntityDamageSourceIndirect}（箭）返回<b>箭</b>；
 *       与 R196 的 immediate entity 语义一致 → 直接用
 *       {@code getImmediateSource()} 判定「攻击者/投射物」；</li>
 *   <li>近战（攻击者是 {@code EntityLivingBase}）→ 取其主手物品
 *       （1.12.2 的 {@code getHeldItemMainhand()} 读 MAINHAND 槽，与 R196 主手语义一致）；</li>
 *   <li>箭矢 → R196 取「箭的物品」，而 1.12.2 的 {@code EntityArrow.getArrowStack()} 是
 *       protected 抽象方法 → <b>取不到</b>；按 R196 口径，箭的物品不带穿刺附魔
 *       （R196 的 {@code EnchantmentPiercing.canEnchantItem} 只允许镐/战斧），
 *       故箭矢场景<b>穿刺恒为 0</b>，与 R196 一致 → 1.12.2 直接按 0 处理，
 *       不做无意义的反射取值；</li>
 *   <li>R196 的穿刺减的是 <b>total_protection</b>（护甲 + 附魔保护 + 药水保护之和），
 *       而非仅护甲部分 → 1.12.2 按同一口径实现（从总防护里扣）。
 *       （注：1.20.1 端 {@code icpm$pierceFactor} 只穿透护甲部分，属该端的既有口径，
 *       本端以 R196 判决源为准。）</li>
 * </ul>
 */
public final class ICPMPiercingHooks {

    private ICPMPiercingHooks() {
    }

    /**
     * R196 {@code DamageSource.getItemAttackedWith()} 的 1.12.2 等价实现：
     * 返回「造成本次伤害的物品」（近战 = 攻击者主手；投射物 = 投射物自身）。
     *
     * @return 物品栈；无法确定时返回 {@code null}
     */
    public static ItemStack getItemAttackedWith(DamageSource source) {
        if (source == null) {
            return null;
        }
        Entity immediate = source.getImmediateSource();
        if (immediate instanceof EntityLivingBase) {
            // R196：EntityLivingBase → getHeldItemStack()（主手）
            return ((EntityLivingBase) immediate).getHeldItemMainhand();
        }
        // R196：EntityArrow（箭本身）/ EntityThrowable（其物品栈）——
        // 二者均不可能带穿刺附魔（R196 只允许镐/战斧），故对穿刺而言恒为 0。
        return null;
    }

    /**
     * R196 {@code float piercing = Enchantment.piercing.getLevelFraction(item) * 5.0f}。
     *
     * @param source 伤害源
     * @return 削去的护甲点数
     */
    public static float getPiercingPoints(DamageSource source) {
        return ICPMEnchantments.getPiercingPoints(getItemAttackedWith(source));
    }
}
