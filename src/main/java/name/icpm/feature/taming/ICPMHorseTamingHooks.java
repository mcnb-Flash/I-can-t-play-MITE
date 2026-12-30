package name.icpm.feature.taming;

import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.util.DamageSource;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ICPM 马匹驯化（R196：野马受击 temper -10；逆反窗口内拒食）。
 *
 * 对应 1.20.1 端 {@code HorseTemperR196ForgeMixin} + {@code HorseFeedR196ForgeMixin}。
 *
 * <p><b>R196 规则</b>：
 * <ul>
 *   <li>玩家攻击未驯服的马 → temper -10（更难驯服）；</li>
 *   <li>野马被攻击后进入「逆反窗口」，窗口内喂食一律拒绝（不消耗食物）。</li>
 * </ul>
 *
 * <p>1.12.2 无 mixin 字段 → 逆反窗口用静态 Map（键 = 马 UUID）。
 */
public final class ICPMHorseTamingHooks {

    /** R196：受击 temper 惩罚 */
    private static final int TEMPER_PENALTY = -10;

    /** 逆反窗口长度（tick）——1.20.1 端同值 */
    private static final long REBELLIOUS_WINDOW_TICKS = 60L;

    private static final Map<UUID, Long> REBELLIOUS_UNTIL = new HashMap<>();

    /** processInteract 钩子触发计数（自检用：证明钩子挂在真正生效的方法上） */
    private static int PROCESS_INTERACT_HITS = 0;

    private ICPMHorseTamingHooks() {
    }

    /**
     * 钩子（RETURN，注入 AbstractHorse.attackEntityFrom(DamageSource, float)）：
     * 未驯服的马被玩家打中 → temper -10 并开启逆反窗口。
     */
    public static void onAttackReturn(AbstractHorse horse, DamageSource source, float amount) {
        if (horse == null || horse.isTame() || horse.world == null || horse.world.isRemote) {
            return;
        }
        // 1.12.2 的 DamageSource 没有 getEntity()（1.13+ 才有），
        // 玩家近战伤害的 damageType 是 "player"（DamageSource.causePlayerDamage）
        if (source != null && "player".equals(source.damageType)) {
            horse.increaseTemper(TEMPER_PENALTY);
            REBELLIOUS_UNTIL.put(horse.getUniqueID(), horse.ticksExisted + REBELLIOUS_WINDOW_TICKS);
        }
    }

    /**
     * 钩子（HEAD_CANCEL_IF，注入 <b>EntityHorse</b>.processInteract(EntityPlayer, EnumHand)）：
     * true = 拒绝本次交互（逆反窗口内喂食被拒）。
     *
     * <p><b>为何必须是 EntityHorse 而不是 AbstractHorse</b>：1.12.2 的
     * {@code processInteract(EntityPlayer, EnumHand)} 只声明在 {@code EntityHorse} 上
     * （AbstractHorse 根本没有该方法），而本框架的 {@code HookRegistry} 按**精确类名**索引，
     * 钩子挂在基类上永不触发（第十七批审计实测确认）。
     */
    public static boolean onProcessInteract(EntityHorse horse, net.minecraft.entity.player.EntityPlayer player,
                                            net.minecraft.util.EnumHand hand) {
        PROCESS_INTERACT_HITS++;
        if (horse == null || horse.isTame() || horse.world == null || horse.world.isRemote) {
            return false;
        }
        Long until = REBELLIOUS_UNTIL.get(horse.getUniqueID());
        if (until == null) {
            return false;
        }
        if (horse.ticksExisted < until) {
            return true; // 逆反窗口内：拒绝（R196 makeHorseRearWithSound）
        }
        REBELLIOUS_UNTIL.remove(horse.getUniqueID());
        return false;
    }

    /** 供自检：processInteract 钩子被触发的次数（证明钩子确实挂在生效的方法上） */
    public static int getProcessInteractHits() {
        return PROCESS_INTERACT_HITS;
    }

    /** 是否处于逆反窗口（自检用纯函数） */
    public static boolean isRebellious(long tickCount, long rebelliousUntil) {
        return tickCount < rebelliousUntil;
    }
}
