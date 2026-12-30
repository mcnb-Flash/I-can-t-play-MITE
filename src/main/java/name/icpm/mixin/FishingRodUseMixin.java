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
 * R196 钓鱼限制 · 抛竿条件（判决源 {@code EntityPlayer.java:2722-2736 canCastFishingRod()}）：
 *
 * <pre>
 *   if (fishEntity != null) return false;                       // 已有浮漂
 *   if (ridingEntity instanceof EntityBoat)  return true;       // 船上
 *   if (ridingEntity instanceof EntityHorse) return true;       // 马背
 *   if (!onGround || isSuspendedInLiquid())  return false;      // 悬空 / 泡在液体里
 *   return !world.getBlockMaterial(headX, headY, headZ).isLiquid();  // 头部不在液体中
 * </pre>
 *
 * 即：只允许在<b>船上 / 马背 / 干燥地面</b>抛竿；游泳（身体或头部处于液体）一律拒绝。
 *
 * <p><b>注入点选择</b>：混合进 {@code FishingRodItem}（而非 {@code Item}），因为原版
 * {@code FishingRodItem} 覆写了 {@code use}，{@code Item.use} 上的注入不会覆盖它；
 * 而 {@code FishingRodItem} 是所有钓竿的基类，原版竿与 ICPM 的 10 种金属竿
 * （{@code ICPMFishingRodItem} 继承它）都会被覆盖到。
 *
 * <p><b>1.21 差异</b>：1.21 已移除 {@code Material}，头部液体判定改用流体状态等价实现。
 */
@Mixin(FishingRodItem.class)
public abstract class FishingRodUseMixin {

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
        // R196: !onGround || isSuspendedInLiquid() → 不可抛
        // （1.21 无 Material；泡在液体 = 水 or 岩浆，与 ICPMSilverCombatMixin 同一判定先例）
        if (!player.onGround() || player.isInWater() || player.isInLava()) {
            cir.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
            cir.cancel();
            return;
        }
        // R196: 头部方块材质为液体 → 不可抛
        BlockPos head = player.blockPosition().above();
        if (!level.getFluidState(head).isEmpty()) {
            cir.setReturnValue(InteractionResultHolder.fail(player.getItemInHand(hand)));
            cir.cancel();
        }
    }
}
