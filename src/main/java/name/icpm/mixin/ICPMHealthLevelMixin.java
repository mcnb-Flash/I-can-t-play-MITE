package name.icpm.mixin;

import name.icpm.feature.health.ICPMHealthHooks;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 升级补满 / 钳制（原 ASM HEAD + RETURN 双钩，改 mixin）。
 *
 * <p>注入 {@code EntityPlayer.addExperience(int)} 的 HEAD 记录升级前上限，RETURN 按差值补满或钳制
 * （镜像 R196 EntityPlayer.java:1765 / :1778）。用 ThreadLocal 传升级前上限（见 ICPMHealthHooks）。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMHealthLevelMixin {

    @Inject(method = "addExperience(I)V", at = @At("HEAD"))
    private void icpm$addXpHead(int amount, CallbackInfo ci) {
        ICPMHealthHooks.onAddExperienceHead((EntityPlayer) (Object) this, amount);
    }

    @Inject(method = "addExperience(I)V", at = @At("RETURN"))
    private void icpm$addXpReturn(int amount, CallbackInfo ci) {
        ICPMHealthHooks.onAddExperienceReturn((EntityPlayer) (Object) this, amount);
    }
}
