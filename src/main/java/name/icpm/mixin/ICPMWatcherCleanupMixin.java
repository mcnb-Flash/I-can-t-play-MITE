package name.icpm.mixin;

import name.icpm.entity.ai.R196BlockDigger;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 实体移除时清理 {@link R196BlockDigger#BY_UUID}，防止跨维度/跨世界残留。 */
@Mixin(Entity.class)
public abstract class ICPMWatcherCleanupMixin {
    @Inject(method = "remove", at = @At("HEAD"))
    private void icpm$clearWatcher(Entity.RemovalReason reason, CallbackInfo ci) {
        R196BlockDigger.BY_UUID.remove(((Entity) (Object) this).getUUID());
    }
}
