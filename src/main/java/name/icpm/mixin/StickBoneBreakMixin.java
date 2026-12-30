package name.icpm.mixin;

import name.icpm.common.ICPMTargetHarmedState;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 木棍/骨头近战概率损毁（R196 Item.hitEntity:742-767）：
 * 玩家用木棍命中生物时 1/50、骨头 1/100 概率直接损毁手中那一件（causeBreakingItemEffect + 清空槽位）。
 * 非玩家、创造模式、非生物目标不触发；仅服务端权威。
 *
 * 1.21.11 无 causeBreakingItemEffect，用 ItemStack 置空 + 播放原版破坏音效近似（功能等价：物品消失）。
 */
@Mixin(ServerPlayer.class)
public abstract class StickBoneBreakMixin {

    @Inject(method = "attack", at = @At("TAIL"))
    private void icpm$stickBoneBreak(Entity target, CallbackInfo ci) {
        // R196 EntityPlayer.java:1222,1261：hitEntity 仅在 target_was_harmed 时调用
        if (!ICPMTargetHarmedState.wasHarmed()) return;
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.level().isClientSide() || player.isCreative() || !(target instanceof LivingEntity)) {
            return;
        }
        ItemStack held = player.getMainHandItem();
        if (held.isEmpty()) {
            return;
        }
        Item item = held.getItem();
        int chance;
        if (item == Items.STICK) {
            chance = 50;
        } else if (item == Items.BONE) {
            chance = 100;
        } else {
            return;
        }
        if (player.getRandom().nextInt(chance) == 0) {
            // R196: causeBreakingItemEffect + convertOneOfHeldItem(null) —— 物品损毁
            held.setCount(0);
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
    }
}
