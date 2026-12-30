package name.icpm.mixin;

import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.combat.ICPMSurroundingsIgnite;

/**
 * R196 燃烧生物点燃周围（{@code Entity.java:517-538}）。
 *
 * <p>R196 写在 {@code onEntityUpdate} 的最后一段（在 {@code firstUpdate = false} 之前），
 * 1.12.2 的 {@code onEntityUpdate} 结构相同，故注入 TAIL —— 时机一致，
 * 且不会影响原版的着火计时 / 传送门 / 摔出世界的处理。
 */
@Mixin(Entity.class)
public abstract class ICPMSurroundingsIgniteMixin {

    @Inject(method = "onEntityUpdate", at = @At("TAIL"))
    private void icpm$igniteSurroundings(CallbackInfo ci) {
        ICPMSurroundingsIgnite.tick((Entity) (Object) this);
    }
}
