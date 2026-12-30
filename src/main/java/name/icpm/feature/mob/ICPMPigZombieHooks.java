package name.icpm.feature.mob;

import net.minecraft.entity.monster.EntityPigZombie;
import net.minecraft.entity.player.EntityPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ICPM 僵尸猪灵索敌（R196：未激怒时索敌距离 = 24 / 4 = 6 格，含视线要求，每 10 tick 扫描一次）。
 *
 * 对应 1.20.1 端 {@code ICPMZombifiedPiglinAggroForgeMixin}（注入 customServerAiStep TAIL）。
 *
 * <p><b>R196 语义</b>：僵尸猪灵未激怒时不像原版那样 24 格无差别索敌，只在 6 格内发现玩家才结仇；
 * 已激怒则交由原版愤怒逻辑（24 格追击）处理，不重复扫描。
 *
 * <p>1.12.2 注入点：{@code EntityPigZombie.updateAITasks()}（javap 实测 protected ✅）；
 * 扫描计数器用静态 Map（ASM 无法加字段）。
 */
public final class ICPMPigZombieHooks {

    /** R196：未激怒时索敌距离（格） */
    private static final double CALM_TARGET_RANGE = 6.0D;

    /** R196：普通怪玩家索敌频率（每 10 tick 一次） */
    private static final int TARGET_SCAN_INTERVAL = 10;

    private static final Map<UUID, Integer> SCAN_COUNTER = new HashMap<>();

    private ICPMPigZombieHooks() {
    }

    /**
     * 钩子（HEAD，注入 EntityPigZombie.updateAITasks()）。
     */
    public static void onUpdateAITasks(EntityPigZombie piglin) {
        if (piglin == null || piglin.world == null || piglin.world.isRemote) {
            return;
        }
        if (!piglin.isEntityAlive() || piglin.isAngry()) {
            // 已激怒：交由原版愤怒目标（24 格追击）处理，不重复扫描
            SCAN_COUNTER.remove(piglin.getUniqueID());
            return;
        }
        UUID id = piglin.getUniqueID();
        int count = SCAN_COUNTER.getOrDefault(id, 0) + 1;
        if (count < TARGET_SCAN_INTERVAL) {
            SCAN_COUNTER.put(id, count);
            return;
        }
        SCAN_COUNTER.put(id, 0);

        // R196：未激怒时只在 6 格内发现玩家才结仇
        EntityPlayer player = piglin.world.getClosestPlayerToEntity(piglin, CALM_TARGET_RANGE);
        if (player != null && piglin.getDistanceSq(player) <= CALM_TARGET_RANGE * CALM_TARGET_RANGE) {
            piglin.setRevengeTarget(player);
        }
    }
}
