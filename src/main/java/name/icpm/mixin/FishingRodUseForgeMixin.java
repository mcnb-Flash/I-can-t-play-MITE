package name.icpm.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 钓鱼限制 · 抛竿条件（判决源 EntityPlayer#canCastFishingRod）：
 * 只允许在<b>船上 / 马背 / 干燥地面</b>抛竿；游泳（身体或头部处于液体）一律拒绝。
 *
 * 1.20.1 适配：Player.fishing 为 public 字段（直取）；头部液体判定用 getFluidState。
 */
@Mixin(FishingRodItem.class)
public class FishingRodUseForgeMixin {

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void icpm$canCastFishingRod(Level level, Player player, InteractionHand hand,
                                        CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        // R196: fishEntity != null → 已有浮漂，走原版「收线」分支，绝不拦截
        if (player.fishing != null) {
            return;
        }
        // R196: 骑船 / 骑马恒允许 —— 船上抛竿是 MITE 最主要的钓鱼方式
        Entity vehicle = player.getVehicle();
        if (vehicle instanceof Boat || vehicle instanceof AbstractHorse) {
            return;
        }
        // R196: !onGround || 泡在液体 → 不可抛
        if (!player.onGround() || player.isInWater() || player.isInLava()) {
            cir.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
            cir.cancel();
            return;
        }
        // R196: 头部方块处于流体中 → 不可抛
        BlockPos head = player.blockPosition().above();
        if (!level.getFluidState(head).isEmpty()) {
            cir.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
            cir.cancel();
        }
    }
}
