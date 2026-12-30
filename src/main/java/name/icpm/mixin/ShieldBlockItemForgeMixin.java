package name.icpm.mixin;

import name.icpm.common.ICPMShieldHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 装盾工具右键格挡（Forge 1.20.1 适配，忠实移植 R196）。
 *
 * <p>带 {@link ICPMShieldHelper#hasShield} 标记的工具：
 *  1) {@code use} → 右键开始使用物品（startUsingItem）并返回 CONSUME，使玩家按住右键进入格挡态；
 *  2) {@code getUseDuration} → 72000，与原版盾牌一致，可长时间保持；
 *  3) {@code getUseAnimation} → BLOCK，使 LivingEntity.isBlocking() 在持用时可能为真（抬手姿态）。
 *
 * <p>真正的"伤害减半 + 工具扣耐久"逻辑在 {@code ShieldBlockHurtForgeMixin}。
 * 标记用 NBT 布尔键（替代 Fabric 的 SHIELD_ATTACHED DataComponent）。
 */
@Mixin(Item.class)
public class ShieldBlockItemForgeMixin {

    /** 右键开始格挡（按住右键保持使用物品态）。 */
    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void icpm$shieldUse(Level level, Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack stack = player.getItemInHand(hand);
        if (ICPMShieldHelper.hasShield(stack)) {
            player.startUsingItem(hand);
            cir.setReturnValue(InteractionResult.CONSUME);
            cir.cancel();
        }
    }

    /** 格挡可长时间保持（与盾牌一致）。 */
    @Inject(method = "getUseDuration", at = @At("HEAD"), cancellable = true)
    private void icpm$shieldUseDuration(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (ICPMShieldHelper.hasShield(stack)) {
            cir.setReturnValue(72000);
        }
    }

    /** 使用动画为 BLOCK，使 isBlocking() 可能为真（抬手姿态）。 */
    @Inject(method = "getUseAnimation", at = @At("HEAD"), cancellable = true)
    private void icpm$shieldUseAnimation(ItemStack stack, CallbackInfoReturnable<UseAnim> cir) {
        if (ICPMShieldHelper.hasShield(stack)) {
            cir.setReturnValue(UseAnim.BLOCK);
        }
    }
}
