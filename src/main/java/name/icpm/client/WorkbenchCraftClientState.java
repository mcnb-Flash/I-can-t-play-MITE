package name.icpm.client;

import name.icpm.network.WorkbenchCraftSyncPacket;
import net.minecraft.client.Minecraft;

/**
 * ICPM 工作台（3x3）合成进度的客户端缓存（Forge 1.20.1）。
 *
 * 与背包 2x2 的 InventoryCraftClientState 分离，避免两者进度互相覆盖。
 * 进度基于客户端游戏刻计算：收到 active 包时以客户端当前游戏刻为起点，
 * startTick 仅作诊断，qualityOrdinal 供 GUI 显示当前品质。
 */
public final class WorkbenchCraftClientState {

    private static boolean active = false;
    private static long durationTick = 0L;
    private static long clientStartTick = 0L;
    private static int qualityOrdinal = 2; // EnumQuality.AVERAGE

    private WorkbenchCraftClientState() {
    }

    public static void onSync(WorkbenchCraftSyncPacket packet) {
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
        qualityOrdinal = packet.getQualityOrdinal();
    }

    public static void clear() {
        active = false;
        durationTick = 0L;
        clientStartTick = 0L;
        qualityOrdinal = 2;
    }

    public static boolean isActive() {
        return active;
    }

    public static int getQualityOrdinal() {
        return qualityOrdinal;
    }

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
