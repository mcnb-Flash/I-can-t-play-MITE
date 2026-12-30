package name.icpm.mixin;

import net.minecraft.world.entity.projectile.FishingHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * FishingHook.timeUntilLured 访问器（蓝月钓鱼加速用）。
 */
@Mixin(FishingHook.class)
public interface FishingHookAccessorForge {

    @Accessor("timeUntilLured")
    int icpm$getTimeUntilLured();

    @Accessor("timeUntilLured")
    void icpm$setTimeUntilLured(int value);
}
