package name.icpm.feature.sleep;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.event.entity.player.SleepingTimeCheckEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * 床规则的两个入口：睡梦中被打断、以及"白天也能睡"。
 *
 * <p><b>白天也能睡</b>：R196 {@code EntityPlayerMP.tryToSleepInBedAt}（{@code :1016-1039}）
 * 完全不看时间，白天照样能上床；1.12.2 原版在 {@code EntityPlayer.trySleep} 里调
 * {@code ForgeEventFactory.fireSleepingTimeCheck}，默认实现是 {@code !world.isDaytime()}。
 * 这里监听那个事件并强制 ALLOW，等于把 R196 的"随时能睡"接回来。
 *
 * <p><b>睡梦中被打断</b>：R196 在 {@code EntityPlayer.onUpdate}（{@code :474-497}）里每 tick 查一次，
 * 附近出现能走到床边的怪、僵尸在挖向床、或者营养归零就直接叫醒。这里同样每 tick 查，
 * 用 {@link ICPMSleepRules#tickSleeping} 承担具体判定（盒内没有敌对生物时只是一次空查询就返回）。
 */
public class ICPMSleepHandler {

    /** 白天/雷暴/任何时候都允许入睡（R196 没有时间限制）。 */
    @SubscribeEvent
    public void onSleepingTimeCheck(SleepingTimeCheckEvent event) {
        event.setResult(Event.Result.ALLOW);
    }

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        EntityPlayer player = event.player;
        if (!(player instanceof EntityPlayerMP)) {
            return;
        }
        ICPMSleepRules.tickSleeping(player);
    }
}
