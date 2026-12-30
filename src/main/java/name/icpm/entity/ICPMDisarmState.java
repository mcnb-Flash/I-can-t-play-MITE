package name.icpm.entity;

import net.minecraft.world.entity.Mob;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 缴械硬直状态（R196 {@code EntityLiving.ticks_disarmed = 40}，EntityPlayer.java:1219）。
 *
 * <p>R196 语义：生物被缴械后 40 tick 内 {@code canPickUpLoot()=false}——不能捡回刚掉落的武器，
 * 每 tick 递减（EntityLiving.java:574-575）。硬直仅 2 秒，采用静态 Map + gameTime 到期时间，
 * 与项目内 {@code BurningCookingHandler} / {@code LivestockState} 的会话态惯例一致。
 */
public final class ICPMDisarmState {

    private static final Map<UUID, Long> DISARMED_UNTIL = new HashMap<>();

    private ICPMDisarmState() {
    }

    /** 缴械成功时调用：禁用该生物拾取 40 tick。 */
    public static void disarm(Mob mob) {
        DISARMED_UNTIL.put(mob.getUUID(), mob.level().getGameTime() + 40L);
    }

    /** 是否处于缴械硬直中（供 canPickUpLoot 注入判定）。 */
    public static boolean isDisarmed(Mob mob) {
        Long until = DISARMED_UNTIL.get(mob.getUUID());
        if (until == null) {
            return false;
        }
        if (mob.level().getGameTime() >= until) {
            DISARMED_UNTIL.remove(mob.getUUID());
            return false;
        }
        return true;
    }

    /** 实体移除时清理，避免 map 泄漏。 */
    public static void forget(Mob mob) {
        DISARMED_UNTIL.remove(mob.getUUID());
    }
}
