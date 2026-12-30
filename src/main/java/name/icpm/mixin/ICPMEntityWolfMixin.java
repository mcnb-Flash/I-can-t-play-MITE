package name.icpm.mixin;

import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.livestock.ICPMSpook;

/**
 * R196 {@code EntityWolf.getLivingSound}（{@code EntityWolf.java:174-176}）：
 * 逃跑中（{@code fleeing}）的狼叫声是 {@code mob.wolf.whine}，优先于驯服/血量分支；
 * 但 {@code looksAngry()} 的 {@code mob.wolf.growl} 排在最前（{@code :168-173}）。
 *
 * <p>1.12.2 {@code EntityWolf.getAmbientSound} 里没有 {@code fleeing} 这一层，
 * 这里在 HEAD 补齐：非愤怒且逃跑中直接返回哀鸣。
 */
@Mixin(EntityWolf.class)
public abstract class ICPMEntityWolfMixin {

    @Inject(method = "getAmbientSound", at = @At("HEAD"), cancellable = true)
    private void icpm$fleeingWhine(CallbackInfoReturnable<SoundEvent> cir) {
        EntityWolf wolf = (EntityWolf) (Object) this;
        if (ICPMSpook.isFleeing(wolf) && !wolf.isAngry()) {
            cir.setReturnValue(SoundEvents.ENTITY_WOLF_WHINE);
        }
    }
}
