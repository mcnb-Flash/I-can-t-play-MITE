package name.icpm.mixin;

import name.icpm.entity.LivestockState;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE 牲畜生理 tick —— 挂到 LivingEntity（tick 声明于 LivingEntity/Entity，Forge 1.20.1 移植）。
 * 由 isLivestock 守卫仅对 Cow/Pig/Sheep/Chicken 生效。
 */
@Mixin(LivingEntity.class)
public abstract class ICPMLivestockTickForgeMixin {

    @Inject(method = "tick", at = @At("TAIL"))
    private void icpm$tick(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide()) {
            return;
        }
        if (!(self instanceof Animal animal) || !LivestockState.Companion.isLivestock(animal)) {
            return;
        }
        LivestockState.Companion.tickLogic(LivestockState.Companion.get(animal), animal);
    }
}
