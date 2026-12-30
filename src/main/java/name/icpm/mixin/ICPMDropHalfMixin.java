package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;

import name.icpm.feature.drop.ICPMFallHalfDropHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 动物摔落半血致死 90% 无掉落（原 ASM HEAD_CANCEL_IF，改 mixin）。
 *
 * <p>dropFewItems(boolean,int) 为 void：取消 → 跳过原方法体（无掉落）。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMDropHalfMixin {

    @Inject(method = "dropFewItems", at = @At("HEAD"), cancellable = true)
    private void icpm$dropHalf(boolean recentlyHit, int looting, CallbackInfo ci) {
        if (ICPMFallHalfDropHooks.gateFallHalfDrop((EntityLivingBase) (Object) this, recentlyHit, looting)) {
            ci.cancel();
        }
    }
}
