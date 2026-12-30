package name.icpm.mixin;

import name.icpm.common.ICPMMixinShared;
import name.icpm.common.ICPMWorldEvil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.Consumer;

/**
 * ICPM 工具耐久消耗 Mixin（Forge 1.20.1 适配）。
 *
 * 1.20.1 的 ItemStack.hurtAndBreak 没有 (int, LivingEntity, EquipmentSlot) 重载，故拦截 3 参
 * (int, LivingEntity, Consumer) 重载：挖掘时由 ICPMDurabilityBreakForgeMixin 写入待处理消耗，
 * 此处 HEAD 拦截、消费待处理值并直接改 damageValue（避免递归），将原版 1 点耐久替换为 ICPM R196 公式结果。
 */
@Mixin(ItemStack.class)
public abstract class ICPMToolDurabilityForgeMixin {

    @Inject(method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), cancellable = true)
    private void icpm$onHurtAndBreak(int amount, LivingEntity entity, Consumer<ItemStack> onBroken, CallbackInfo ci) {
        if (entity.level().isClientSide()) return;
        if (!(entity instanceof ServerPlayer player)) return;

        ItemStack stack = (ItemStack) (Object) this;
        if (stack.isEmpty() || !stack.isDamageableItem()) return;

        Integer pendingCost = ICPMMixinShared.getPendingBreakCost();
        if (pendingCost != null) {
            ICPMMixinShared.clearPendingBreakCost();
            ci.cancel();
            applyDurabilityCost(stack, pendingCost, player);
        }
    }

    @Unique
    private void applyDurabilityCost(ItemStack stack, int cost, ServerPlayer player) {
        // 统一层叠：腐蚀性皮肤诅咒×2 + 技术不佳×(1+0.25档)（已含在 layerDurability 内）
        cost = ICPMWorldEvil.INSTANCE.layerDurability(player, stack, cost);
        int unbreakingLevel = EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, stack);
        int actualDamage = 0;
        for (int i = 0; i < cost; i++) {
            if (unbreakingLevel > 0 && player.getRandom().nextInt(100) < unbreakingLevel * 15) {
                continue;
            }
            actualDamage++;
        }
        if (actualDamage > 0) {
            int newDamage = stack.getDamageValue() + actualDamage;
            stack.setDamageValue(newDamage);
            if (newDamage >= stack.getMaxDamage()) {
                stack.shrink(1);
            }
        }
    }
}
