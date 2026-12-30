package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;

import name.icpm.feature.drop.ICPMPlayerDeathDropHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 玩家死亡掉落物寿命延长 15 分钟（原 ASM RETURN 钩，改 mixin）。
 *
 * <p>掉落物在 onDeath 内生成，故挂 onDeath 返回处（等价 TAIL）。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMDeathDropMixin {

    @Inject(method = "onDeath", at = @At("RETURN"))
    private void icpm$deathDrop(DamageSource source, CallbackInfo ci) {
        ICPMPlayerDeathDropHooks.onDeathReturn((EntityLivingBase) (Object) this, source);
    }
}
