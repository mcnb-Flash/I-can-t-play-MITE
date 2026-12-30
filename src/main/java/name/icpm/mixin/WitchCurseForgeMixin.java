package name.icpm.mixin;

import name.icpm.curse.ICPMCurse;
import name.icpm.curse.ICPMCurseManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 女巫诅咒施放：女巫远程攻击（投掷药水）时，若玩家诅咒槽空闲，1/4 概率立即诅咒。
 */
@Mixin(Witch.class)
public abstract class WitchCurseForgeMixin {

    @Inject(method = "performRangedAttack", at = @At("HEAD"))
    private void icpm$curseOnAttack(LivingEntity target, float power, CallbackInfo ci) {
        if (!(target instanceof ServerPlayer player)) {
            return;
        }
        if (!ICPMCurseManager.INSTANCE.curseSlotFree(player)) {
            return;
        }
        Witch witch = (Witch) (Object) this;
        if (witch.getRandom().nextInt(4) != 0) {
            return; // R196 1/4 概率
        }
        ICPMCurseManager.INSTANCE.curse(player, witch, ICPMCurse.Companion.getRandom(witch.getRandom()),
                ICPMCurseManager.CURSE_DELAY_TICKS);
    }
}
