package name.icpm.feature.armor;

import net.minecraft.util.DamageSource;

/**
 * R196 {@code EntityLivingBase.getNaturalDefense(DamageSource)} 在 1.12.2 的承载接口。
 *
 * <p>R196 的防护是「自然防御 + 护甲 + 药水」三段的<b>线性相加</b>（{@code EntityLivingBase.java:1060-1077}），
 * 1.12.2 没有 {@code getNaturalDefense} 这一环，故由本接口把各生物自己的自然防御值交给
 * {@link ICPMArmorValueHooks#getTotalProtection} 汇总。</p>
 *
 * <p>实现方一律返回「本生物贡献的那一份」，基类默认 0 不必返回。</p>
 */
public interface ICPMNaturalDefense {

    /**
     * R196 {@code getNaturalDefense(DamageSource)} 的生物专属部分。
     *
     * @param source 伤害源；穿甲伤害（{@code bypassesMundaneArmor}）通常应返回 0
     */
    float getNaturalDefenseBonus(DamageSource source);
}
