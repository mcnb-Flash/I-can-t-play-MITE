package name.icpm.mixin;

import name.icpm.curse.ICPMCurse;
import name.icpm.curse.ICPMCurseManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 诅咒：无法开启箱子（R196 BlockChest 语义）。被诅咒玩家右键箱子（含陷阱箱）直接失败。
 */
@Mixin(ChestBlock.class)
public abstract class ChestBlockForgeMixin {

    // 1.20.1 的 ChestBlock 只有 use(BlockState, Level, BlockPos, Player, InteractionHand, BlockHitResult)；
    // useWithoutItem 是 1.20.5+ 才拆出来的名字，沿用会导致注入点找不到而静默跳过。
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void icpm$blockChestOpen(BlockState state, Level level, BlockPos pos, Player player,
                                     InteractionHand hand, BlockHitResult hit,
                                     CallbackInfoReturnable<InteractionResult> cir) {
        if (ICPMCurseManager.INSTANCE.isCursed(player, ICPMCurse.CANNOT_OPEN_CHESTS, true)) {
            cir.setReturnValue(InteractionResult.FAIL);
        }
    }
}
