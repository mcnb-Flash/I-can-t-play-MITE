package name.icpm.mixin;

import name.icpm.common.ICPMDevMode;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 游戏模式归一（R196 语义）—— 堵住**所有**“变更为非生存”的路径。
 *
 * <p>1.20.1 中所有游戏模式变更最终都汇聚到
 * {@code ServerPlayerGameMode.setGameModeForPlayer(GameType, GameType)}——包括
 * {@code /gamemode}、第三方 mod，以及**从存档恢复玩家数据**（外部工具改档的入口）。
 *
 * <p>因此在收敛点把目标模式归一为 {@code SURVIVAL}，可一次性覆盖全部路径；归一后的值会被原版存档逻辑写回。
 *
 * <p>dev 模式开启时不干预玩家模式。
 */
@Mixin(ServerPlayerGameMode.class)
public class ICPMGameModeNormalizeForgeMixin {

    /** {@code setGameModeForPlayer(GameType target, GameType previous)} —— ordinal 0 = 目标模式。 */
    @ModifyVariable(method = "setGameModeForPlayer", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 1)
    private GameType icpm$normalizeToSurvival(GameType gameType) {
        if (ICPMDevMode.INSTANCE.isEnabled()) {
            return gameType; // dev 模式：不修改玩家模式
        }
        return gameType == GameType.SURVIVAL ? gameType : GameType.SURVIVAL;
    }
}
