package name.icpm.mixin;

import name.icpm.common.ICPMFoodProperties;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 可食用但 1.20.1 原版无 FoodProperties 的物品接入（种子/地狱疣/糖/蛋）。
 *
 * 判决源：R196 `Item.java:162/216/224/225/235`（ItemSeeds/ItemFood 均继承食物、
 * itemUseDuration=32）与 `ItemEgg.java:17`（ItemEgg extends ItemFood, satiation=1, nutrition=3）。
 * 1.20.1 原版这些物品没有 FoodProperties，右键不会进入 use-item 计时，
 * `LivingEntityUseItemEvent.Finish` 亦不会触发，导致 ICPMFoodStats 完全收不到进食事件。
 *
 * 本 Mixin 让 `Item.isEdible()` 与 `Item.getFoodProperties()` 对这 6 个物品返回 R196 食物，
 * 使原版进食流程正常启动；真实 satiation/nutrition 仍由 ICPMFoodStats.FOOD_VALUES 接管。
 * 种子右键耕地由 ItemNameBlockItem.useOn 优先处理（对齐 R196 hasIngestionPriority=false），
 * 蛋右键投掷由 EggItem.use 优先处理（对齐 R196 ItemEgg.onItemRightClick）。
 */
@Mixin(Item.class)
public class R196ConsumableItemsForgeMixin {

    private String icpm$r196Path() {
        return BuiltInRegistries.ITEM.getKey((Item) (Object) this).getPath();
    }

    @Inject(method = "isEdible", at = @At("HEAD"), cancellable = true)
    private void icpm$r196IsEdible(CallbackInfoReturnable<Boolean> cir) {
        if (ICPMFoodProperties.isDefaultConsumable(icpm$r196Path())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getFoodProperties", at = @At("HEAD"), cancellable = true)
    private void icpm$r196FoodProperties(CallbackInfoReturnable<FoodProperties> cir) {
        String path = icpm$r196Path();
        if (ICPMFoodProperties.isDefaultConsumable(path)) {
            cir.setReturnValue(ICPMFoodProperties.consumableFoodProperties(path));
        }
    }
}
