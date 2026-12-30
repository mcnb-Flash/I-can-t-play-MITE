package name.icpm.mixin;

import name.icpm.common.PlayerStatsManager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 进食门控（忠实移植 Fabric PlayerMixin.icpm$onCanEat）：
 * - ignoreHunger=true（金苹果等特殊物品）不受限制；
 * - ignoreHunger=false（普通食物）：饱食度满且饱和度满时拒绝进食。
 *
 * 判定复用 Forge 既有助手 {@code PlayerStatsManager.canEat(player)}（@JvmStatic，
 * 语义：foodLevel < maxFood || saturationLevel < foodLevel）。
 * 1.20.1 {@code Player.canEat(boolean)} 存在（javap 实测）。
 */
@Mixin(Player.class)
public abstract class ICPMPlayerFoodForgeMixin {

    @Inject(method = "canEat", at = @At("HEAD"), cancellable = true)
    private void icpm$onCanEat(boolean ignoreHunger, CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player) (Object) this;
        // 金苹果等特殊物品（ignoreHunger=true）不受限制
        if (!ignoreHunger && !PlayerStatsManager.canEat(player)) {
            cir.setReturnValue(false);
        }
    }
}
