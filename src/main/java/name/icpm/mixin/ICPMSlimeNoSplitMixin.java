package name.icpm.mixin;

import name.icpm.feature.slime.ICPMSlimeHooks;
import net.minecraft.entity.monster.EntitySlime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 史莱姆燃烧时不分裂（原 ASM HEAD 钩，改 mixin）。
 *
 * <p>1.12.2 的分裂逻辑在 {@code EntitySlime.setDead()} 内（循环 getSlimeSize() 次）。
 * 钩子把燃烧中史莱姆的尺寸置 0，使分裂循环次数为 0，完全不分裂（见 ICPMSlimeHooks.onSetDead）。
 */
@Mixin(EntitySlime.class)
public abstract class ICPMSlimeNoSplitMixin {

    @Inject(method = "setDead", at = @At("HEAD"))
    private void icpm$noSplit(CallbackInfo ci) {
        ICPMSlimeHooks.onSetDead((EntitySlime) (Object) this);
    }
}
