package name.icpm.mixin;

import name.icpm.entity.LivestockState;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE 牲畜成长门槛 —— 挂到 AgeableMob（setAge 声明于此，Forge 1.20.1 移植）。
 * 由 isLivestock 守卫仅对 Cow/Pig/Sheep/Chicken 生效（Villager 等同为 AgeableMob 但非 Animal，会被跳过）。
 */
@Mixin(AgeableMob.class)
public abstract class ICPMLivestockGrowthForgeMixin {

    @Inject(method = "setAge(I)V", at = @At("HEAD"), cancellable = true)
    private void icpm$gateGrowth(int age, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Animal animal) || !LivestockState.Companion.isLivestock(animal)) {
            return;
        }
        AgeableMob am = (AgeableMob) animal;
        LivestockState s = LivestockState.Companion.get(animal);
        if (am.isBaby() && age > am.getAge() && (s.isDesperateForFood() || s.isDesperateForWater())) {
            ci.cancel();
        }
    }
}
