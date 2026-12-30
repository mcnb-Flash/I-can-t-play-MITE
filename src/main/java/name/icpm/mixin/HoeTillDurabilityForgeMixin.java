package name.icpm.mixin;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 锄头耕地耐久消耗（R196 规则）。
 *
 * <p>锄地一次消耗 50 点耐久（原版每次只扣 1 点）。本 mixin 在 useOn 成功后额外扣 49 点，
 * 合计 50 点；使用 hurtAndBreak 触发耐久附魔减免。
 * 1.20.1 适配：HoeItem.useOn(UseOnContext) 返回 InteractionResult；hurtAndBreak(int, LivingEntity, EquipmentSlot) 存在。
 */
@Mixin(HoeItem.class)
public class HoeTillDurabilityForgeMixin {

    @Inject(method = "useOn", at = @At("RETURN"))
    private void icpm$hoeTillDurability(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        if (cir.getReturnValue() != InteractionResult.SUCCESS) {
            return;
        }
        ItemStack stack = context.getItemInHand();
        Player player = context.getPlayer();
        if (player == null || stack.isEmpty()) {
            return;
        }
        // 原版已扣 1 点，额外再扣 49 点，总共 50 点
        // 1.20.1 签名：hurtAndBreak(int, LivingEntity, Consumer<LivingEntity>)（EquipmentSlot 重载是 1.21 才加）
        stack.hurtAndBreak(49, player, (p) -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
    }
}
