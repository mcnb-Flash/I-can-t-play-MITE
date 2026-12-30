package name.icpm.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * ICPM 睡眠机制调整（R196 百科，忠实移植自 Fabric ICPMDaySleepMixin）：
 * 1. 白天小睡：白天睡觉不跳时间（仅躺床回血，可主动起床）；
 * 2. 度过夜晚后醒来时间 = 第二个游戏日早上 5:00（原版为 0:00/6:00）。
 *
 * 1.20.1 结构核验（javap -c ServerLevel）：
 * - tick() 内 areEnoughSleeping(I)Z 仅 1 处（ordinal=0）；
 * - tick() 内 setDayTime(J)V 仅 1 处（ordinal=0 = 睡眠跳跃分支 l-l%24000）；
 *   正常时间流逝 setDayTime(getDayTime()+1) 在独立的 tickTime() 内，不受影响；
 * - tick() 内 wakeUpAllPlayers()V 仅 1 处。
 */
@Mixin(ServerLevel.class)
public abstract class ICPMDaySleepForgeMixin {

    /**
     * 重定向第一个 areEnoughSleeping（跳时间判定）：
     * - 白天(<13000)返回 false → 不跳时间（仅躺床回血）；
     * - 到达/经过 5:00(>=23000)后也返回 false → 避免到达次日 5:00 后每 tick 反复跳、把时间卡在 5:00；
     *   此时正常时间流逝恢复，玩家可继续卧床。
     * - 仅当“夜晚且尚未到 5:00”时(13000<=now<23000)才允许原版跳时间逻辑。
     */
    @Redirect(method = "tick",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/server/players/SleepStatus;areEnoughSleeping(I)Z",
                    ordinal = 0))
    private boolean icpm$noDaytimeSkip(SleepStatus sleepStatus, int i) {
        ServerLevel level = (ServerLevel) (Object) this;
        long now = level.getDayTime() % 24000L;
        if (now < 13000L || now >= 23000L) {
            return false;
        }
        return sleepStatus.areEnoughSleeping(i);
    }

    /**
     * 跳过夜晚后醒来时间 = 第二天 5:00（原版跳至 0:00 = 6:00，提前 1000 tick = 1 小时）。
     *
     * 1.20.1 tick() 内 setDayTime 仅此一处调用（ordinal=0），
     * 正常流逝的 setDayTime 位于 tickTime()，不受本重定向影响。
     */
    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;setDayTime(J)V", ordinal = 0))
    private void icpm$wakeAtDawn(ServerLevel level, long time) {
        level.setDayTime(time - 1000L);
    }

    /**
     * 度过夜晚到达次日 5:00 后，取消原版“跳时间后强制全体起床(wakeUpAllPlayers)”的逻辑，
     * 让玩家不被强制弹起，可自行选择继续卧床；时间从 5:00 起恢复正常流逝。
     */
    @Redirect(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;wakeUpAllPlayers()V"))
    private void icpm$keepInBed(ServerLevel level) {
        // 故意留空：跳过 wakeUpAllPlayers，玩家保持卧床
    }
}
