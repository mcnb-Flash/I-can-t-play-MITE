package name.icpm.mixin;

import net.minecraft.block.BlockReed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

import name.icpm.feature.farming.ICPMSugarCaneHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 甘蔗生长（原 ASM HEAD_CANCEL_IF，改 mixin）。
 *
 * <p>updateTick(World,BlockPos,IBlockState,Random) 为 void：取消 = R196 条件下不长（跳过原版生长）。
 */
@Mixin(BlockReed.class)
public abstract class ICPMSugarCaneMixin {

    @Inject(method = "updateTick", at = @At("HEAD"), cancellable = true)
    private void icpm$sugarCane(World world, BlockPos pos, IBlockState state, Random rand, CallbackInfo ci) {
        if (ICPMSugarCaneHooks.onUpdateTick((BlockReed) (Object) this, world, pos, state, rand)) {
            ci.cancel();
        }
    }
}
