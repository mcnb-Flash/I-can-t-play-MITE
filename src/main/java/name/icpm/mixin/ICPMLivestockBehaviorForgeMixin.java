package name.icpm.mixin;

import name.icpm.entity.ICPMLivestock;
import name.icpm.entity.LivestockState;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.nbt.CompoundTag;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE 牲畜行为逻辑 —— 集中挂载到 Animal（Forge 1.20.1 移植）。
 * 1.20.1 适配：NBT 方法签名用 CompoundTag（Fabric 1.21.11 用 ValueInput/ValueOutput）；
 * 伴生对象静态字段名为 Companion（非 INSTANCE）。
 * 所有注入均以 isLivestock 守卫，仅对 Cow/Pig/Sheep/Chicken 真正生效。
 */
@Mixin(Animal.class)
public abstract class ICPMLivestockBehaviorForgeMixin {

    // 交配门槛（Animal.setInLove）
    @Inject(method = "setInLove", at = @At("HEAD"), cancellable = true)
    private void icpm$gateBreed(Player player, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Animal animal) || !LivestockState.Companion.isLivestock(animal)) {
            return;
        }
        if (!LivestockState.Companion.get(animal).isWell()) {
            ci.cancel();
        }
    }

    // 幼崽继承双亲健康值（Animal.finalizeSpawnChildFromBreeding）
    @Inject(method = "finalizeSpawnChildFromBreeding", at = @At("TAIL"))
    private void icpm$adoptWellness(ServerLevel level, Animal parent, AgeableMob child, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Animal animal) || !LivestockState.Companion.isLivestock(animal)) {
            return;
        }
        if (!(child instanceof ICPMLivestock)) {
            return;
        }
        LivestockState me = LivestockState.Companion.get(animal);
        LivestockState other = LivestockState.Companion.get((Entity) (Object) parent);
        LivestockState kid = LivestockState.Companion.get((Entity) child);
        kid.setFood(Math.min(me.getFood(), other.getFood()));
        kid.setWater(Math.min(me.getWater(), other.getWater()));
        kid.setFreedom(Math.min(me.getFreedom(), other.getFreedom()));
    }

    // NBT 持久化（Entity.addAdditionalSaveData / readAdditionalSaveData）
    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void icpm$writeNbt(CompoundTag output, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!LivestockState.Companion.isLivestock(self)) {
            return;
        }
        LivestockState.Companion.writeNbt(LivestockState.Companion.get(self), output);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void icpm$readNbt(CompoundTag tag, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!LivestockState.Companion.isLivestock(self)) {
            return;
        }
        LivestockState.Companion.readNbt(LivestockState.Companion.get(self), tag);
    }
}
