package name.icpm.mixin;

import name.icpm.common.ICPMDevMode;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 登录期游戏模式归一（防外部改档的第二道保险）。
 *
 * <p>存档里的 {@code playerGameType} 若被外部工具改成创造，玩家进世界时实际上已经被
 * {@link ICPMGameModeNormalizeForgeMixin} 在收敛点归一；此处再显式核对一次并给出提示，
 * 同时确保归一后的值随存档保存写回。
 *
 * <p>注意：原 Fabric 端此处还调用了 {@code DataSeal.verifyAndHandle}（文件级防篡改），
 * 该体系已全线废弃，故此处不再包含——仅保留 R196 的“非生存模式登录归一”语义。
 *
 * <p>dev 模式开启时不干预玩家模式。
 */
@Mixin(PlayerList.class)
public class ICPMPlayerJoinGateForgeMixin {

    @Inject(method = "placeNewPlayer", at = @At("TAIL"), require = 1)
    private void icpm$normalizeOnJoin(Connection connection, ServerPlayer player, CallbackInfo ci) {
        if (ICPMDevMode.INSTANCE.isEnabled()) {
            return;
        }
        if (player.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) {
            player.setGameMode(GameType.SURVIVAL);
            player.sendSystemMessage(Component.literal(
                    "§c[ICPM] 检测到非生存模式，已按 R196 规则重置为生存。"));
        }
    }
}
