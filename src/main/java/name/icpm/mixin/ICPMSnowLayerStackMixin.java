package name.icpm.mixin;

import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 ItemSnowBlock.java:7-20 + BlockPlayer.useItemOn tryAddToExistingSnow(rc, player, 8)：
 * 手持整块雪（1.21.11 的 minecraft:snow，即 SnowLayerBlock 物品）对已有雪层放置时，
 * 优先一次补满 8 层（不超过 MAX_HEIGHT=8），而非原版逐层 +1。
 *
 * 1.21.11 SnowLayerBlock.getStateForPlacement 原生只做 min(8, 现有层数+1)，
 * 对应 R196 的单层 ItemSnow；故在此对整块雪物品覆盖为 +8，等价于 tryAddToExistingSnow。
 */
@Mixin(SnowLayerBlock.class)
public class ICPMSnowLayerStackMixin {

    @Inject(method = "getStateForPlacement", at = @At("RETURN"), cancellable = true)
    private void icpm$stackEightLayers(BlockPlaceContext ctx, CallbackInfoReturnable<BlockState> cir) {
        if (!ctx.getItemInHand().is(Blocks.SNOW.asItem())) return;
        BlockState existing = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (!existing.is(Blocks.SNOW)) return;
        int layers = Math.min(SnowLayerBlock.MAX_HEIGHT, existing.getValue(SnowLayerBlock.LAYERS) + 8);
        cir.setReturnValue(existing.setValue(SnowLayerBlock.LAYERS, layers));
    }
}
