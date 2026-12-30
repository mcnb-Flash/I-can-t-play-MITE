package name.icpm.feature.heal;

import net.minecraft.entity.EntityLivingBase;

/**
 * R196 回血授权守卫（1.12.2 移植）。
 *
 * {@link ICPMHealHooks#onHeal} 会取消玩家在非和平难度的自然回血（R196 已移除食物饱食度回血），
 * 但 ICPM 自身产生的回血（再生附魔、饱和回血等）必须经此授权，否则也会被一并取消。
 *
 * 用法：任何 ICPM 逻辑要直接给玩家/实体回血时，调用 {@link #healAuthorized} 而非裸调 heal()。
 * 线程局部标志在 finally 中清除，避免泄漏到同线程后续 heal()。
 */
public final class ICPMHealGuard {

    private static final ThreadLocal<Boolean> AUTHORIZED = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private ICPMHealGuard() {
    }

    /** 经此授权的回血会绕过 DisableVanillaHealing 的取消。 */
    public static void healAuthorized(EntityLivingBase entity, float amount) {
        AUTHORIZED.set(Boolean.TRUE);
        try {
            entity.heal(amount);
        } finally {
            AUTHORIZED.remove();
        }
    }

    /** 当前线程是否处于 ICPM 授权回血中（由 {@link ICPMHealHooks} 读取）。 */
    static boolean isAuthorized() {
        return AUTHORIZED.get() == Boolean.TRUE;
    }
}
