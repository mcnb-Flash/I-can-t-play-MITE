package name.icpm.mixin;

import name.icpm.feature.gamemode.ICPMGameModeHooks;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.world.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 游戏模式归一（原 ASM HEAD_CANCEL_IF + 重入守卫，改 mixin）。
 *
 * <p>非生存模式时取消本次 setGameType，并由钩子以 SURVIVAL 重新调用一次（守卫标记避免无限递归）。
 * 逻辑见 ICPMGameModeHooks.onSetGameType。
 */
@Mixin(PlayerInteractionManager.class)
public abstract class ICPMGameModeMixin {

    @Inject(method = "setGameType(Lnet/minecraft/world/GameType;)V", at = @At("HEAD"), cancellable = true)
    private void icpm$normalizeGameType(GameType gameType, CallbackInfo ci) {
        if (ICPMGameModeHooks.onSetGameType((PlayerInteractionManager) (Object) this, gameType)) {
            ci.cancel();
        }
    }
}
