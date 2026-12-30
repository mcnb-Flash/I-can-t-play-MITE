package name.icpm.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 食物数据接管（R196 FoodStats 双槽系统适配，Forge 1.20.1）。
 *
 * 原版 FoodData 仅作为"显示层"（foodLevel=nutrition、saturationLevel=satiation），其消耗/回血/饥饿/
 * 进食数值逻辑全部由 ICPMFoodStats.tick（PlayerMixin/PlayerTickEvent 驱动）接管。本 Mixin 禁用：
 * 1. FoodData.tick(Player) —— 禁用原版饱食度消耗、原版回血、饥饿伤害（避免与 R196 heal/starve 双重结算）。
 * 2. addExhaustion(float) —— 禁用原版活动疲劳累积（R196 消耗速率固定，不随活动变化）。
 *
 * 注意：不取消 eat(...) —— 1.20.1 无 DataComponents，食物效果（生鸡肉中毒、金苹果吸收等）仍由原版
 * eat 施加，R196 数值由 ICPMFoodStats.syncToFoodData 每 tick 钳制回 nutrition/satiation 显示层。
 */
@Mixin(FoodData.class)
public class FoodDataForgeMixin {

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void icpm$disableVanillaTick(Player player, CallbackInfo ci) {
        ci.cancel();
    }

    @Inject(method = "addExhaustion", at = @At("HEAD"), cancellable = true)
    private void icpm$disableExhaustion(float value, CallbackInfo ci) {
        ci.cancel();
    }
}
