package name.icpm.mixin;

import name.icpm.curse.ICPMCurse;
import name.icpm.curse.ICPMCurseManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 诅咒：无法奔跑（R196 EntityPlayer 禁疾跑）—— 拦截 setSprinting(true)。
 */
@Mixin(LivingEntity.class)
public abstract class CurseRunForgeMixin {

    @Inject(method = "setSprinting", at = @At("HEAD"), cancellable = true)
    private void icpm$blockSprint(boolean sprinting, CallbackInfo ci) {
        if (!sprinting) {
            return;
        }
        if ((Object) this instanceof ServerPlayer player
                && ICPMCurseManager.INSTANCE.isCursed(player, ICPMCurse.CANNOT_RUN, true)) {
            ci.cancel();
        }
    }
}
