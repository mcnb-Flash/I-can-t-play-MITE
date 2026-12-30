package name.icpm.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.ZombifiedPiglin;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 EntityPigZombie「靠近索敌」语义移植：
 * - 猪人始终把玩家列为潜在目标；
 * - 未激怒（angerLevel < 1）时索敌距离 = 24 / 4 = 6 格（含视线要求）；
 * - 索敌选中新玩家即 becomeAngryAt(target)（激怒，400~800 tick）；
 * - 激怒后以完整 24 格距离追击，直至 anger 耗尽恢复短索敌。
 *
 * 1.20.1 的 ZombifiedPiglin.customServerAiStep() 为 protected、无 ServerLevel 形参，从实体自取。
 * 1.20.1 无 level.getNearestPlayer(entity, range)，改用 ServerLevel.players() 遍历取最近玩家。
 */
@Mixin(ZombifiedPiglin.class)
public abstract class ICPMZombifiedPiglinAggroForgeMixin {

    /** R196：未激怒时索敌距离 = 24 / 4 = 6 格（含视线要求）。 */
    private static final float ICPM_CALM_TARGET_RANGE = 6.0f;

    /** R196 updateEntityActionState 普通怪玩家索敌频率（每 10 tick 一次）。 */
    private static final int ICPM_TARGET_SCAN_INTERVAL = 10;

    private int icpm$targetScanCounter = 0;

    @Inject(method = "customServerAiStep", at = @At("TAIL"), require = 1)
    private void icpm$calmNearbyPlayerAggro(CallbackInfo ci) {
        ZombifiedPiglin piglin = (ZombifiedPiglin) (Object) this;
        if (!piglin.isAlive()) {
            return;
        }
        ServerLevel level = (ServerLevel) piglin.level();
        NeutralMob neutral = (NeutralMob) (Object) this;
        // 已激怒：交由 vanilla anger 目标（24 格追击）处理；激怒中不重复扫描
        if (neutral.isAngry()) {
            return;
        }
        // 已有其它目标（如其它僵尸猪灵攻击触发）时跳过
        if (piglin.getTarget() != null) {
            return;
        }
        if (++icpm$targetScanCounter < ICPM_TARGET_SCAN_INTERVAL) {
            return;
        }
        icpm$targetScanCounter = 0;

        // R196 findPlayerToAttack：取范围内最近玩家
        Player nearest = icpm$findNearestPlayer(level, piglin, ICPM_CALM_TARGET_RANGE);
        if (nearest == null) {
            return;
        }
        // R196 requiresLineOfSightToTargets=true：索敌需要视线
        if (!piglin.getSensing().hasLineOfSight(nearest)) {
            return;
        }

        // R196 becomeAngryAt(target)：选中新玩家即激怒（触发音效/移速提升/24 格追击均走 vanilla）
        neutral.setPersistentAngerTarget(nearest.getUUID());
        neutral.startPersistentAngerTimer();
        piglin.setTarget(nearest);
    }

    private static Player icpm$findNearestPlayer(ServerLevel level, Entity from, double range) {
        Player best = null;
        double bestSq = range * range;
        for (net.minecraft.server.level.ServerPlayer p : level.players()) {
            double d = from.distanceToSqr(p);
            if (d <= bestSq) {
                bestSq = d;
                best = p;
            }
        }
        return best;
    }
}
