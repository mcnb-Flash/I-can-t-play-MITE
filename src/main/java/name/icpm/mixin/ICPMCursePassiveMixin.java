package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;

import name.icpm.feature.curse.ICPMCurseHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 诅咒被动效果（无法屏息 / 植物缠绕 / 末影人敌视，原 ASM HEAD 钩，改 mixin）。
 *
 * <p>与 ICPMMoonFrenzyMixin（EntityLivingBase.onLivingUpdate）并存于玩家：两者均为 HEAD 独立注入，互不冲突。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMCursePassiveMixin {

    @Inject(method = "onLivingUpdate", at = @At("HEAD"))
    private void icpm$cursePassive(CallbackInfo ci) {
        ICPMCurseHooks.onLivingUpdate((EntityPlayer) (Object) this);
    }
}
