package name.icpm.mixin;

import name.icpm.feature.shield.ICPMShieldAttach;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.EnumAction;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 装盾工具右键格挡 —— 逐条对照 1.21.11 端 {@code ShieldBlockItemMixin}。
 *
 * <p>带装盾标记（{@link ICPMShieldAttach}）的工具：
 * <ol>
 *   <li>右键进入使用物品态（1.21.11：{@code player.startUsingItem(hand)}；
 *       1.12.2 对应 {@code player.setActiveHand(hand)}），返回 CONSUME；</li>
 *   <li>使用时长 72000（与盾牌一致），保证右键可长时间保持格挡态；</li>
 *   <li>使用动画返回 NONE —— <b>不返回 BLOCK</b>：1.12.2 的
 *       {@code isActiveItemStackBlocking()} 由 {@code getItemUseAction()==BLOCK} 驱动，
 *       为真会触发原版盾路径把伤害完全归零（{@code attackEntityFrom} 里
 *       {@code canBlockDamageSource} 分支 {@code amount = 0}），吞掉我们的减半。
 *       格挡判定由 {@code ICPMShieldBlockHurtMixin} 自建（isHandActive + NBT 标记），
 *       与 1.21.11 的 {@code isBlockingWithShield} 同构。代价：无格挡抬手姿态动画（记录在案）。</li>
 * </ol>
 */
@Mixin(Item.class)
public abstract class ICPMShieldBlockItemMixin {

    /** 右键开始格挡（按住右键保持使用物品态）。 */
    @Inject(method = "onItemRightClick", at = @At("HEAD"), cancellable = true)
    private void icpm$shieldUse(World world, EntityPlayer player, EnumHand hand,
                                CallbackInfoReturnable<ActionResult<ItemStack>> cir) {
        ItemStack stack = player.getHeldItem(hand);
        if (ICPMShieldAttach.has(stack)) {
            player.setActiveHand(hand);
            cir.setReturnValue(new ActionResult<>(EnumActionResult.SUCCESS, stack));
            cir.cancel();
        }
    }

    /** 格挡可长时间保持（与盾牌一致）。 */
    @Inject(method = "getMaxItemUseDuration", at = @At("HEAD"), cancellable = true)
    private void icpm$shieldUseDuration(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (ICPMShieldAttach.has(stack)) {
            cir.setReturnValue(72000);
            cir.cancel();
        }
    }

    /** 使用动画 NONE（不触发原版盾归零路径，见类注释）。 */
    @Inject(method = "getItemUseAction", at = @At("HEAD"), cancellable = true)
    private void icpm$shieldUseAction(ItemStack stack, CallbackInfoReturnable<EnumAction> cir) {
        if (ICPMShieldAttach.has(stack)) {
            cir.setReturnValue(EnumAction.NONE);
            cir.cancel();
        }
    }
}
