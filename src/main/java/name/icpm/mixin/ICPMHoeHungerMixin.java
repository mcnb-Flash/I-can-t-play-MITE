package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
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
 * R196 锄地饥饿（{@code ItemHoe.java:82-88}）。
 *
 * <pre>
 *   player.tryDamageHeldItem(DamageSource.generic, 50);
 *   player.addHungerServerSide(world.getBlockHardness(x, y, z) / 2.0f
 *           * EnchantmentHelper.getEnduranceModifier(player));
 *   world.setBlock(x, y, z, Block.tilledField.blockID);
 * </pre>
 *
 * <p>1.12.2 的 {@code ItemHoe.onItemUse} 同样只对草方块/泥土生效、同样在服务端分支里，
 * 但完全没有饥饿消耗。这里在方法返回 {@code SUCCESS} 后补上：
 * 取被锄的那格原本的硬度（草 0.6 / 土 0.5）除以 2，再乘耐力附魔系数
 * {@code 1 - level*0.2}（{@code EnchantmentHelper.java:356-358}）。
 *
 * <p>只在服务端加：1.12.2 的 {@code onItemUse} 客户端不会走这条路（客户端是预测 + 发包），
 * 但仍加 {@code isRemote} 兜底，避免某些模组双端调用时算两遍。
 */
@Mixin(ItemHoe.class)
public abstract class ICPMHoeHungerMixin {

    @Inject(method = "onItemUse", at = @At("RETURN"))
    private void icpm$hoeHunger(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
                                EnumFacing facing, float hitX, float hitY, float hitZ,
                                CallbackInfoReturnable<EnumActionResult> cir) {
        if (worldIn.isRemote || cir.getReturnValue() != EnumActionResult.SUCCESS) {
            return;
        }
        ItemStack stack = player.getHeldItem(hand);
        if (stack.isEmpty() || !(stack.getItem() instanceof ItemHoe)) {
            return;
        }
        float hardness = worldIn.getBlockState(pos).getBlockHardness(worldIn, pos);
        if (hardness <= 0.0F) {
            return;
        }
        player.addExhaustion(hardness / 2.0F
                * name.icpm.feature.enchantment.ICPMEnchantmentEffects.enduranceHungerModifier(player));
    }
}
