package name.icpm.mixin;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import name.icpm.feature.moon.ICPMPrecipitationHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 血月全群系降雨（原 ASM RETURN_MODIFY，改 mixin）。
 *
 * <p>改写 World.isRainingAt(BlockPos) 返回值：原判定 false 且主世界血月日 → 翻转为 true。
 */
@Mixin(World.class)
public abstract class ICPMPrecipitationMixin {

    @Inject(method = "isRainingAt", at = @At("RETURN"), cancellable = true)
    private void icpm$isRainingAt(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        boolean original = cir.getReturnValue();
        cir.setReturnValue(ICPMPrecipitationHooks.onIsRainingAt((World) (Object) this, original, pos));
    }
}
