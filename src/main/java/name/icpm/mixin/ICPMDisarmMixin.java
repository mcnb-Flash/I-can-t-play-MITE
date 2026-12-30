package name.icpm.mixin;

import name.icpm.entity.ICPMDisarmState;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 缴械硬直：R196 EntityLiving.canPickUpLoot()（:1094-1101）在 ticks_disarmed>0 时返回 false。
 * 让被缴械生物 40 tick 内捡不回刚掉落的武器（R196 EntityPlayer.java:1219）。
 */
@Mixin(Mob.class)
public abstract class ICPMDisarmMixin {

    @Inject(method = "canPickUpLoot", at = @At("RETURN"), cancellable = true)
    private void icpm$blockPickupWhenDisarmed(CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValue() && ICPMDisarmState.isDisarmed((Mob) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
