package name.icpm.common;

/**
 * 近战「目标确实受到负面影响」标志，等价于 R196
 * {@code EntityPlayer.attackTargetEntityWithCurrentItem} 的 {@code target_was_harmed}
 * （{@code EntityDamageResult.entityWasNegativelyAffected()}）。
 *
 * <p>R196 仅在该标志为真时调用 {@code held_item_stack.hitEntity(...)}（扣耐久、木棍/骨头损毁），
 * 目标无敌 / 免疫 / 伤害为零时仍会击退但不扣耐久。1.21.11 的等价信号是
 * {@code Player.attack} 内 {@code Entity.hurtOrSimulate} 的布尔返回值，
 * 由 {@code ICPMTechAttackMixin} 在攻击入口清零、在该调用出口写入。
 *
 * <p>使用 ThreadLocal：{@code Player.attack} 在主线程同步完成，HEAD → hurtOrSimulate →
 * {@code ServerPlayer.attack} TAIL 处于同一调用栈，不会跨线程或跨次攻击串扰。
 */
public final class ICPMTargetHarmedState {

    private static final ThreadLocal<Boolean> HARMED = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private ICPMTargetHarmedState() {
    }

    /** Player.attack 入口清零，防止提前 return 的攻击沿用上次结果。 */
    public static void reset() {
        HARMED.set(Boolean.FALSE);
    }

    /** 写入 hurtOrSimulate 的返回值（弱击有击退时为 true）。 */
    public static void set(boolean harmed) {
        HARMED.set(harmed);
    }

    /** 供 ServerPlayer.attack TAIL 的耐久/损毁注入读取。 */
    public static boolean wasHarmed() {
        return HARMED.get();
    }
}
