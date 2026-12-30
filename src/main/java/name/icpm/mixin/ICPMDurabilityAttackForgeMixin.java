package name.icpm.mixin;

import name.icpm.common.ICPMDurability;
import name.icpm.common.ICPMMixinShared;
import name.icpm.item.ICPMToolProperties;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * ICPM 攻击耐久消耗（Forge 1.20.1 适配）。
 *
 * 攻击实体时按 R196 公式计算工具耐久消耗：max(int(100 × 攻击衰减率), 1)。
 * 写入待处理值（经 ICPMMixinShared），再触发一次 hurtAndBreak(1)，由 ICPMToolDurabilityForgeMixin
 * 在汇点消费、统一施加 layerDurability（腐蚀性皮肤诅咒×2 + 技术不佳倍率 + 耐久三减免）。
 * 1.20.1 的 hurtAndBreak 无 (int, LivingEntity, EquipmentSlot) 重载，故用 3 参 (int, LivingEntity, Consumer)。
 */
@Mixin(net.minecraft.world.entity.player.Player.class)
public class ICPMDurabilityAttackForgeMixin {

    @Inject(method = "attack", at = @At("TAIL"))
    private void icpm$applyAttackDurability(Entity target, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.level().isClientSide()) return;

        ItemStack heldItem = player.getMainHandItem();
        if (heldItem.isEmpty() || !heldItem.isDamageableItem()) return;
        if (!ICPMToolProperties.isICPMTool(heldItem)) return;
        if (!(target instanceof LivingEntity)) return;

        float attackDecay = ICPMToolProperties.getAttackDecayRate(heldItem);
        if (attackDecay <= 0) return;

        int cost = ICPMDurability.calculateAttackDecay(attackDecay);
        ICPMMixinShared.setPendingBreakCost(cost);
        heldItem.hurtAndBreak(1, player, (Consumer<LivingEntity>) (_e) -> { });
    }
}
