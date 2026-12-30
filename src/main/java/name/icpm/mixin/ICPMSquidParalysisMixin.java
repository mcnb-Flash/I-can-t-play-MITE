package name.icpm.mixin;

import net.minecraft.entity.passive.EntitySquid;

import name.icpm.feature.squid.ICPMSquidHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 鱿鱼触碰麻痹（原 ASM HEAD 钩，改 mixin）。
 *
 * <p>1.12.2 的 EntitySquid 无 onCollideWithPlayer，故注入 onLivingUpdate。
 */
@Mixin(EntitySquid.class)
public abstract class ICPMSquidParalysisMixin {

    @Inject(method = "onLivingUpdate", at = @At("HEAD"))
    private void icpm$squidParalysis(CallbackInfo ci) {
        ICPMSquidHooks.onLivingUpdate((EntitySquid) (Object) this);
    }
}
