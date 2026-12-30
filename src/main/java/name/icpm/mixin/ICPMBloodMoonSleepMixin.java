package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;

import name.icpm.feature.moon.ICPMMoonHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 血月整夜不能睡（原 ASM HEAD_CANCEL_WITH_VALUE，改 mixin）。
 *
 * <p>EntityPlayerMP 覆写 trySleep（服务端睡眠逻辑），故挂 EntityPlayerMP。
 * 钩子返回非 null（OTHER_PROBLEM）= 取消入睡；返回 null = 放行。
 */
@Mixin(EntityPlayerMP.class)
public abstract class ICPMBloodMoonSleepMixin {

    @Inject(method = "trySleep", at = @At("HEAD"), cancellable = true)
    private void icpm$trySleep(BlockPos bedLocation, CallbackInfoReturnable<EntityPlayer.SleepResult> cir) {
        EntityPlayer.SleepResult result = ICPMMoonHooks.onTrySleep((EntityPlayerMP) (Object) this, bedLocation);
        if (result != null) {
            cir.setReturnValue(result);
            cir.cancel();
        }
    }
}
