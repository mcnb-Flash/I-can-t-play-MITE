package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBucketMilk;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.food.ICPMFoodHandler;

/**
 * 牛奶桶的 R196 食物值（{@code ItemBucketMilk.java:21}）。
 *
 * <p>R196 {@code ItemBucketMilk.onItemUseFinish}（{@code ItemBucketMilk.java:27-33}）：
 * <pre>
 *   if (player.onServer()) {
 *       player.clearActivePotions();
 *       player.foodStats.addFoodValue(this);   // setFoodValue(0, 4, true, false, false)
 *   }
 * </pre>
 * {@code clearActivePotions} 在 1.12.2 的 {@code ItemBucketMilk.onItemUseFinish} 里本来就有
 * （{@code player.curePotionEffects(stack)}），缺的只有「一份 0 饱腹 / 4 营养 / 含蛋白质」的食物值。
 *
 * <p>为什么打 HEAD 而不是 Overwrite：{@code ItemBucketMilk} 自带「喝掉后把桶还回去」的容器逻辑，
 * 重写整个方法容易把那段漏掉；只补投喂，其余保持原版。
 */
@Mixin(ItemBucketMilk.class)
public abstract class ICPMDrinkMixin {

    /**
     * R196 牛奶桶是 {@code setAlwaysEdible()} 的食物，喝之前要过 {@code EntityPlayer.canEatAndDrink}
     * （{@code EntityPlayer.java:1808-1813}）：在水里无法呼吸时喝不下、反胃时喝不下。
     *
     * <p>1.12.2 的 {@code ItemBucketMilk.onItemRightClick} 无条件 {@code setActiveHand} + SUCCESS，
     * 所以这里单独补判定。
     */
    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true)
    private void icpm$canDrink(World worldIn, EntityPlayer playerIn, net.minecraft.util.EnumHand handIn,
                               CallbackInfoReturnable<net.minecraft.util.ActionResult<ItemStack>> cir) {
        if (!name.icpm.feature.food.ICPMNutrition.canEatAndDrink(playerIn)) {
            cir.setReturnValue(new net.minecraft.util.ActionResult<>(
                    net.minecraft.util.EnumActionResult.FAIL, playerIn.getHeldItem(handIn)));
        }
    }

    @Inject(method = "onItemUseFinish", at = @At("HEAD"))
    private void icpm$milkFoodValue(ItemStack stack, World worldIn, EntityLivingBase entityLiving,
                                    CallbackInfoReturnable<ItemStack> cir) {
        if (worldIn.isRemote || !(entityLiving instanceof EntityPlayer)) {
            return;
        }
        ICPMFoodHandler.addFoodValue((EntityPlayer) entityLiving, stack);
    }
}
