package name.icpm.mixin;

import name.icpm.entity.ai.R196BlockDigger;
import name.icpm.entity.monster.EarthElementalEntity;
import name.icpm.entity.monster.GhoulEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 {@code EntityAnimalWatcher.java:279-309} 挖掘状态持久化（6 字段写入 NBT）。
 *
 * <p>1.21.11 的 {@code Entity} 无 {@code getPersistentData()}，改由 {@code Mob} 的
 * {@code addAdditionalSaveData} / {@code readAdditionalSaveData} 承载；
 * 并将 {@link R196BlockDigger#BY_UUID} 在实体移除时清理，避免跨维度残留。</p>
 */
@Mixin(Mob.class)
public abstract class ICPMWatcherStateMixin {

    private boolean icpm$isWatcher() {
        Object self = this;
        return self instanceof Zombie || self instanceof EarthElementalEntity || self instanceof GhoulEntity;
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void icpm$saveWatcher(ValueOutput output, CallbackInfo ci) {
        if (!icpm$isWatcher()) {
            return;
        }
        R196BlockDigger digger = R196BlockDigger.BY_UUID.get(((Mob) (Object) this).getUUID());
        if (digger != null) {
            digger.save(output);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void icpm$loadWatcher(ValueInput input, CallbackInfo ci) {
        if (!icpm$isWatcher()) {
            return;
        }
        R196BlockDigger digger = R196BlockDigger.BY_UUID.get(((Mob) (Object) this).getUUID());
        if (digger != null) {
            digger.load(input);
        }
    }
}
