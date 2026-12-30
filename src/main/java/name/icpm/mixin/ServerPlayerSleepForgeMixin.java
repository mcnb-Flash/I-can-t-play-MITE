package name.icpm.mixin;

import name.icpm.common.ICPMMoonPhase;
import name.icpm.curse.ICPMCurse;
import name.icpm.curse.ICPMCurseManager;
import com.mojang.datafixers.util.Either;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 诅咒无法入眠 + 血月之夜无法入睡（R196：整夜不能睡觉）。
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerSleepForgeMixin {

    @Inject(method = "startSleepInBed", at = @At("HEAD"), cancellable = true)
    private void icpm$blockSleep(BlockPos pos, CallbackInfoReturnable<Either<Player.BedSleepingProblem, Unit>> cir) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (ICPMCurseManager.INSTANCE.isCursed(player, ICPMCurse.CANNOT_SLEEP, true)) {
            cir.setReturnValue(Either.left(Player.BedSleepingProblem.OTHER_PROBLEM));
            return;
        }
        if (ICPMMoonPhase.INSTANCE.isBloodMoonNight(player.level())) {
            player.displayClientMessage(Component.translatable("message.icpm.blood_moon_no_sleep"), true);
            cir.setReturnValue(Either.left(Player.BedSleepingProblem.OTHER_PROBLEM));
        }
    }
}
