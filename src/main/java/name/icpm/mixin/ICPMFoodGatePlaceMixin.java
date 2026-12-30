package name.icpm.mixin;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 地基机制②（续）：无食物能量时禁止放置硬度 > 0 的方块（Block.java:2053）。
 *
 * <p>判决源：{@code if (this.getBlockHardness(metadata) > 0.0f && !player.hasFoodEnergy() && !player.inCreativeMode()) return false;}
 *
 * <p>1.12.2 口径：玩家饥饿（foodLevel<=0 且 saturation<=0）且非创造模式时，
 * 若所放方块 hardness > 0 则取消放置（返回 FAIL）。
 */
@Mixin(ItemBlock.class)
public abstract class ICPMFoodGatePlaceMixin {

    /**
     * {@code ItemBlock.block} 是 protected final，无法 @Shadow（非 private 目标不允许 aliases），
     * 走公开入口 {@code getBlock()}（SRG {@code func_179223_d}）。
     */
    private Block icpm$block() {
        return ((ItemBlock) (Object) this).getBlock();
    }

    @Inject(method = "onItemUse", at = @At("HEAD"), cancellable = true)
    private void icpm$gatePlacementOnNoFood(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
                                            EnumFacing facing, float hitX, float hitY, float hitZ,
                                            CallbackInfoReturnable<EnumActionResult> cir) {
        if (player.capabilities.isCreativeMode) {
            return;
        }
        if (player.getFoodStats().getFoodLevel() > 0 || player.getFoodStats().getSaturationLevel() > 0.0f) {
            return;
        }
        float hardness = this.icpm$block().getDefaultState().getBlockHardness(worldIn, pos);
        if (hardness > 0.0f) {
            cir.setReturnValue(EnumActionResult.FAIL);
            cir.cancel();
        }
    }

    /**
     * R196 {@code EntityPlayer.java:2524}：放置方块成功后
     * {@code addHungerServerSide(min(block.getBlockHardness(0), 20.0f) * 耐力系数)}。
     *
     * <p>这是 MITE 最肉痛的饥饿来源之一——放一块石头（hardness 1.5）就扣 1.5 饥饿，
     * 而 4.0 才掉 1 点饱食度。1.12.2 原版放置方块完全不消耗饥饿。
     */
    @Inject(method = "onItemUse", at = @At("RETURN"))
    private void icpm$placeHunger(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
                                  EnumFacing facing, float hitX, float hitY, float hitZ,
                                  CallbackInfoReturnable<EnumActionResult> cir) {
        if (cir.getReturnValue() != EnumActionResult.SUCCESS) {
            return;
        }
        if (player.capabilities.isCreativeMode || player.world.isRemote) {
            return;
        }
        float hardness = this.icpm$block().getDefaultState().getBlockHardness(worldIn, pos);
        if (hardness > 0.0f) {
            player.addExhaustion(Math.min(hardness, 20.0F)
                    * name.icpm.feature.enchantment.ICPMEnchantmentEffects.enduranceHungerModifier(player));
        }
    }
}
