package name.icpm.feature.heal;

/**
 * R196 {@code EntityLivingBase} 上两个可覆写的生物活性开关。
 *
 * <p>移植口径：R196 把这两个方法做成实例方法由子类覆写，1.12.2 无法往基类加虚方法，
 * 改用接口 + 基类默认实现（{@link ICPMNaturalHealing#healsWithTime} 等静态方法里的兜底分支）。
 * 需要覆写的实体 {@code implements} 本接口即可。
 *
 * <p>R196 全部覆写点（全文实测，仅此三处）：
 * <ul>
 *   <li>{@code EntityEarthElemental.java:342-350}：{@code healsWithTime = true}，
 *       {@code isEntityBiologicallyAlive = false}（土元素会自愈但不出心形粒子）；</li>
 *   <li>{@code EntityFireElemental.java:166-171}：两者皆 false（火元素被水/雪球打掉血后不会回）；</li>
 *   <li>{@code EntitySnowman.java:147-160}：两者皆 false。</li>
 * </ul>
 */
public interface ICPMBiologicallyAlive {

    /** R196 {@code EntityLivingBase.healsWithTime()}：是否参与「每 1000 tick 回 10%」。 */
    boolean healsWithTime();

    /** R196 {@code EntityLivingBase.isEntityBiologicallyAlive()}：回血/药水是否按生物算。 */
    boolean isBiologicallyAlive();
}
