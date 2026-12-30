package name.icpm.mixin;

import name.icpm.ICPMItemsExtra;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 BlockGlass.dropBlockAsEntityItem：玻璃被破坏时掉落 6 个玻璃碎片（shardGlass）。
 * 精准采集交回原版（getDrops 已掉整块玻璃）；其余情形掉 6 碎片；玻璃板掉 1 碎片。
 * 染色玻璃/染色玻璃板 R196 不掉碎片，故不处理。
 *
 * 注：Forge 1.12.2 移植时此逻辑可改为 ASM coremod 或 BlockBreakEvent 处理，无需 mixin。
 */
@Mixin(BlockBehaviour.class)
public abstract class ICPMGlassShardForgeMixin {

    @Inject(method = "spawnAfterBreak", at = @At("HEAD"), cancellable = true)
    private void icpm$glassShards(BlockState state, ServerLevel level, BlockPos pos,
                                  ItemStack tool, boolean dropXp, CallbackInfo ci) {
        if (state.is(Blocks.GLASS)) {
            Block.popResource(level, pos, new ItemStack(ICPMItemsExtra.GLASS_SHARD.get(), 6));
            ci.cancel();
        } else if (state.is(Blocks.GLASS_PANE)) {
            Block.popResource(level, pos, new ItemStack(ICPMItemsExtra.GLASS_SHARD.get(), 1));
            ci.cancel();
        }
    }
}
