package name.icpm.mixin;

import name.icpm.common.ICPMMoonPhase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/**
 * 血月叫醒已睡玩家（R196 `WorldServer.java:293-306`）：
 * `sleeping_prevented = isBloodMoon(false)` 时跳过跳时判定并执行 `wakeAllPlayersGently()`。
 * 1.21 无全天跳时闸门可复用，改为每 tick 在血月日对所有已睡玩家执行
 * {@code stopSleepInBed(true, true)}（等价于原版 {@code wakeUpAllPlayers} 的温和叫醒），
 * 玩家不再处于睡眠态即无法触发晨间跳时。
 */
@Mixin(ServerLevel.class)
public abstract class ICPBloodMoonWakeMixin {

    @Inject(method = "tick", at = @At("HEAD"))
    private void icpm$bloodMoonWake(BooleanSupplier shouldKeepTicking, CallbackInfo ci) {
        ServerLevel level = (ServerLevel) (Object) this;
        if (!ICPMMoonPhase.isBloodMoonDay(level)) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isSleeping()) {
                player.stopSleepInBed(true, true);
            }
        }
    }
}
