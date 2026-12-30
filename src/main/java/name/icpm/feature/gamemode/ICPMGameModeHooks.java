package name.icpm.feature.gamemode;

import net.minecraft.world.GameType;

/**
 * ICPM 游戏模式归一（非 dev 模式时，任何对玩家模式的设置都归一为生存）。
 *
 * 对应 1.20.1 端 {@code ICPMGameModeNormalizeForgeMixin}（@ModifyVariable 把
 * {@code setGameModeForPlayer} 的目标模式归一为 SURVIVAL）。
 *
 * <p><b>1.12.2 差异</b>：框架没有「改参数」能力，改为 HEAD_CANCEL_IF + **重入守卫**：
 * 目标模式非生存时取消本次调用，并以 SURVIVAL 重新调用一次（守卫标记保证只归一一次，不会无限递归）。
 */
public final class ICPMGameModeHooks {

    /** 重入守卫：归一调用本身不再被拦截（服务端单线程，布尔标记足够） */
    private static boolean inNormalize = false;

    private ICPMGameModeHooks() {
    }

    /**
     * 钩子（HEAD_CANCEL_IF，注入 PlayerInteractionManager.setGameType(GameType)）：
     * true = 取消本次调用（由本钩子代为以归一值重新调用）。
     */
    public static boolean onSetGameType(net.minecraft.server.management.PlayerInteractionManager manager,
                                        GameType gameType) {
        if (inNormalize || gameType == null || gameType == GameType.SURVIVAL) {
            return false; // 已是生存 / 归一调用本身 → 放行
        }
        inNormalize = true;
        try {
            manager.setGameType(GameType.SURVIVAL);
        } finally {
            inNormalize = false;
        }
        return true; // 取消原调用（已代为以生存模式执行）
    }
}
