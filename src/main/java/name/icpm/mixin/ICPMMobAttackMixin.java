package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;

import name.icpm.feature.drop.ICPMFallHalfDropHooks;
import name.icpm.feature.slime.ICPMSlimeCorrosionHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 史莱姆腐蚀 + 摔落半血掉落标记（原 ASM HEAD 钩，改 mixin）。
 *
 * <p>覆盖非玩家活体（动物/怪物）。玩家分支由 {@link ICPMSlimeCorrosionPlayerMixin} 单独处理，
 * 因 EntityPlayerMP 覆写 attackEntityFrom，基类钩子对服务端玩家不生效。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMMobAttackMixin {

    @Inject(method = "attackEntityFrom", at = @At("HEAD"))
    private void icpm$slimeCorrosion(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ICPMSlimeCorrosionHooks.onAttackEntityFrom((EntityLivingBase) (Object) this, source, amount);
    }

    @Inject(method = "attackEntityFrom", at = @At("HEAD"))
    private void icpm$fallHalfMark(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        ICPMFallHalfDropHooks.markFallHalf((EntityLivingBase) (Object) this, source, amount);
    }
}
