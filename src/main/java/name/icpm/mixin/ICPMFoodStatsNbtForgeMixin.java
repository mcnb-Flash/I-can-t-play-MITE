package name.icpm.mixin;

import name.icpm.common.ICPMFoodStats;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 FoodStats 双槽持久化（Forge 1.20.1）。
 *
 * ICPMFoodStats 提供了 load/save(CompoundTag)，但此前全树只有 PlayerEvent.Clone 调用，
 * 缺少真正的玩家存档挂接，服务器重启后 satiation/nutrition/hunger/healProgress 会全部丢失。
 *
 * 不能挂在 Forge 的 PlayerEvent.SaveToFile：实测 1.20.1 PlayerDataStorage.save
 * 先调 player.saveWithoutId(...) 写盘，最后才 firePlayerSavingEvent，此时改 NBT 已来不及。
 * 因此注入 Player.addAdditionalSaveData / readAdditionalSaveData 的 RETURN，
 * 与 Forge 自身的 ForgeCaps/ForgePersistentData 同处一个玩家根标签，时机正确。
 */
@Mixin(Player.class)
public abstract class ICPMFoodStatsNbtForgeMixin {

    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void icpm$saveFoodStats(CompoundTag tag, CallbackInfo ci) {
        CompoundTag sub = new CompoundTag();
        ICPMFoodStats.INSTANCE.save((Player) (Object) this, sub);
        tag.put("icpm_food_stats", sub);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void icpm$loadFoodStats(CompoundTag tag, CallbackInfo ci) {
        if (tag.contains("icpm_food_stats", CompoundTag.TAG_COMPOUND)) {
            ICPMFoodStats.INSTANCE.load((Player) (Object) this,
                    tag.getCompound("icpm_food_stats"));
        }
    }
}
