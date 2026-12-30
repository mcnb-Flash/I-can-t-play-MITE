package name.icpm.client;

import name.icpm.network.InventoryCraftSyncPacket;
import net.minecraft.client.Minecraft;

/**
 * 背包 2x2 合成进度的客户端缓存（Forge 1.20.1）。
 *
 * 忠实移植 Fabric `InventoryCraftClientState`（供 InventoryScreenCraftForgeMixin 绘制进度条）。
 *
 * 进度条完全基于客户端游戏刻计算：收到 active 包时以客户端当前游戏刻作为起点，
 * 避免直接复用服务端 startTick（客户端与服务端游戏刻不同步会导致进度条错乱）。
 */
public final class InventoryCraftClientState {

    private static boolean active = false;
    private static long durationTick = 0L;
    private static long clientStartTick = 0L;

    private InventoryCraftClientState() {
    }

    /** 收到服务端同步包时调用（须在客户端主线程）。 */
    public static void onSync(InventoryCraftSyncPacket packet) {
        if (!packet.getActive()) {
            clear();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        active = true;
        durationTick = packet.getDurationTick();
        clientStartTick = mc.level.getGameTime();
    }

    public static void clear() {
        active = false;
        durationTick = 0L;
        clientStartTick = 0L;
    }

    public static boolean isActive() {
        return active;
    }

    public static long getDurationTick() {
        return durationTick;
    }

    /** 当前进度 0.0 ~ 1.0 */
    public static float getProgress(long currentTick) {
        if (!active || durationTick <= 0L) {
            return 0f;
        }
        return Math.min(1.0f, (float) (currentTick - clientStartTick) / (float) durationTick);
    }

    public static boolean isComplete(long currentTick) {
        if (!active || durationTick <= 0L) {
            return false;
        }
        return (currentTick - clientStartTick) >= durationTick;
    }
}
