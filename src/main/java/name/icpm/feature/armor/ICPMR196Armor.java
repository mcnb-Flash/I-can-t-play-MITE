package name.icpm.feature.armor;

/**
 * 自定义护甲向 R196 线性减伤体系自报数值。
 *
 * <p><b>为什么需要这个接口</b>：{@link ICPMArmorValueHooks} 是整体接管
 * {@code EntityLivingBase.applyArmorCalculations} 的（R196 线性减法 vs 1.12.2 百分比曲线），
 * 接管后 1.12.2 自己的 {@code ArmorMaterial.getDamageReductionAmount} 完全不再参与计算，
 * 护甲能减多少伤只取决于本接口／原版物品表给出的两个数：
 * <ul>
 *   <li>{@link #r196MaterialProtection()} —— R196 {@code ItemArmor.getMaterialProtection()}，
 *       <b>锁甲已经是「材质值 − 2」之后的结果</b>；</li>
 *   <li>{@link #r196NumComponents()} —— R196 {@code getNumComponentsForDurability()}，
 *       头盔 5 / 胸甲 8 / 护腿 7 / 靴子 4。</li>
 * </ul>
 *
 * <p>1.12.2 原生护甲（皮革/金/铁/锁甲/钻石）仍走 {@link ICPMArmorValueHooks} 里的物品表，
 * 只有 icpm 自建护甲需要实现本接口。
 */
public interface ICPMR196Armor {

    /** R196 {@code ItemArmor.getMaterialProtection()}：锁甲实现方需自行扣除 2。 */
    int r196MaterialProtection();

    /** R196 {@code getNumComponentsForDurability()}：5 / 8 / 7 / 4。 */
    int r196NumComponents();
}
