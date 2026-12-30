package name.icpm.mixin;

import name.icpm.curse.ICPMCurseManager;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 诅咒随玩家 NBT 持久化（Forge 1.20.1）：读档恢复在线诅咒表，写档保存 pending/realized 状态。
 * 1.20.1 用 CompoundTag 版 addAdditionalSaveData / readAdditionalSaveData（1.21.x 为 ValueOutput/ValueInput）。
 */
@Mixin(Player.class)
public abstract class CurseDataForgeMixin {

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void icpm$writeCurseData(CompoundTag tag, CallbackInfo ci) {
        ICPMCurseManager.INSTANCE.save((Player) (Object) this, tag);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void icpm$readCurseData(CompoundTag tag, CallbackInfo ci) {
        ICPMCurseManager.INSTANCE.load((Player) (Object) this, tag);
    }
}
