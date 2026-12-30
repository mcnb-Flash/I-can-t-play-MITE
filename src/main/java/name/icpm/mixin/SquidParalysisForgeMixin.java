package name.icpm.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 鱿鱼触碰麻痹 —— R196 EntitySquid.onCollideWithPlayer_ 忠实移植。
 *
 * R196 原文：服务端、玩家距鱿鱼 <1.0 格、不在船上 -> 缓慢 III（200 tick）。
 *
 * 1.20.1 的 Squid 没有 onCollideWithPlayer_ 钩子，注入 Squid.aiStep TAIL
 * （GlowSquid 覆写 aiStep 且内部调用 super.aiStep()，故本注入同时覆盖原版鱿鱼与发光鱿鱼）。
 * 用 tickCount 节流近似「碰撞事件」（每 20 tick 检查一次，效果时长 200 tick 足够维持
 * R196 的「接触期间持续减速 + 离开后残留 10 秒」手感）。
 * 1.20.1 无 level.getNearestPlayer(entity, range)，改用 ServerLevel.players() 遍历。
 */
@Mixin(Squid.class)
public abstract class SquidParalysisForgeMixin {

    @Inject(method = "aiStep", at = @At("TAIL"), require = 1)
    private void icpm$squidTouchSlow(CallbackInfo ci) {
        Squid self = (Squid) (Object) this;
        if (!(self.level() instanceof ServerLevel level)) {
            return;
        }
        if (self.tickCount % 20 != 0) {
            return; // 节流：每秒检查一次
        }
        Player nearest = icpm$findNearestPlayer(level, self, 1.2);
        if (nearest == null) {
            return;
        }
        if (nearest.isSpectator() || nearest.isCreative()) {
            return;
        }
        // R196：坐在船上免疫（墨水触手碰不到船内玩家）
        if (nearest.getVehicle() instanceof Boat) {
            return;
        }
        if (self.distanceToSqr(nearest) < 1.0 * 1.0) {
            nearest.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 200, 2));
        }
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
