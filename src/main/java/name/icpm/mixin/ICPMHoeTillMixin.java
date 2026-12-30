package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemHoe;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import name.icpm.feature.farming.ICPMHoeTillHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 锄头耕地耐久（一次耕地共扣 50 点，原 ASM RETURN_MODIFY，改 mixin）。
 *
 * <p>仅 EntityHoe（精确类名索引）：耕地成功（SUCCESS）时额外补扣 49（合计 50）。
 */
@Mixin(ItemHoe.class)
public abstract class ICPMHoeTillMixin {

    @Inject(method = "onItemUse", at = @At("RETURN"), cancellable = true)
    private void icpm$hoeTill(EntityPlayer player, World world, BlockPos pos, EnumHand hand, EnumFacing facing,
                              float hitX, float hitY, float hitZ, CallbackInfoReturnable<EnumActionResult> cir) {
        EnumActionResult result = cir.getReturnValue();
        cir.setReturnValue(ICPMHoeTillHooks.onItemUse((ItemHoe) (Object) this, result, player, world, pos, hand,
                facing, hitX, hitY, hitZ));
    }
}
