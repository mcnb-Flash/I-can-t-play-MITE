package name.icpm.mixin;

import net.minecraft.block.BlockCake;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.FoodStats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.food.ICPMFoodHandler;

/**
 * 蛋糕：R196 吃一片走的是临时 {@code ItemFood cake_slice = new ItemFood(2, 2, 1000/6, true, false, false)}
 * （{@code BlockCake.java:100}），即 2 饱腹 / 2 营养 / 166 糖 / 有蛋白质。
 *
 * <p>1.12.2 的 {@code BlockCake} 直接调 {@code player.getFoodStats().addStats(2, 0.1F)}，
 * 换算出来只有 0.4 点饱和度，糖与营养标签全丢。这里 redirect 成 R196 的蛋糕片六元组。
 */
@Mixin(BlockCake.class)
public abstract class ICPMBlockCakeMixin {

    /**
     * R196 吃蛋糕片之前先过 {@code player.canIngest(cake_slice, 0)}（{@code BlockCake.java:101}）：
     * 饱和与营养都满了、或者只差营养但饱和已满时吃不下。1.12.2 只看 {@code canEat(false)}
     * （= 饥饿值未满 20），上限随等级的语义完全对不上。
     */
    @Inject(method = "onBlockActivated", at = @At("HEAD"), cancellable = true)
    private void icpm$canEatCake(World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn,
                                 net.minecraft.util.EnumHand hand, net.minecraft.util.EnumFacing facing,
                                 float hitX, float hitY, float hitZ,
                                 CallbackInfoReturnable<Boolean> cir) {
        if (!name.icpm.feature.food.ICPMNutrition.canIngest(
                playerIn, ICPMFoodHandler.CAKE_SLICE, false)) {
            cir.setReturnValue(false);
        }
    }

    @Redirect(method = "eatCake",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/FoodStats;addStats(IF)V"))
    private void icpm$eatCakeSlice(FoodStats stats, int nutrition, float saturationModifier,
                                   World worldIn, BlockPos pos, IBlockState state, EntityPlayer playerIn) {
        ICPMFoodHandler.eatCakeSlice(playerIn);
    }
}
