package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.DamageSource;

import name.icpm.feature.slime.ICPMSlimeCorrosionHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 史莱姆腐蚀（玩家分支，原 ASM HEAD 钩，改 mixin）。
 *
 * <p>EntityPlayerMP 覆写 attackEntityFrom，故玩家腐蚀必须挂在 EntityPlayerMP 上，
 * 基类 EntityLivingBase 的钩子对服务端玩家不生效（与 1.20.1 端同口径）。
 */
@Mixin(EntityPlayerMP.class)
public abstract class ICPMSlimeCorrosionPlayerMixin {

    @Inject(method = "attackEntityFrom", at = @At("HEAD"))
    private void icpm$slimeCorrosion(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ICPMSlimeCorrosionHooks.onAttackEntityFrom((EntityLivingBase) (Object) this, source, amount);
    }
}
