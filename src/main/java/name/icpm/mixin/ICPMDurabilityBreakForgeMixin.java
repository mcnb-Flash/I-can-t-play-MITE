package name.icpm.mixin;

import name.icpm.common.ICPMDurability;
import name.icpm.common.ICPMBlockHardness;
import name.icpm.common.ICPMMixinShared;
import name.icpm.item.ICPMToolProperties;
import name.icpm.common.ICPMWorldEvil;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 挖掘耐久消耗（Forge 1.20.1 适配）。
 *
 * destroyBlock HEAD 计算 ICPM 耐久消耗并写入待处理值（经 ICPMMixinShared），
 * 由 ICPMToolDurabilityForgeMixin 在 hurtAndBreak 汇点消费；若未被消费（创造/无工具损耗），
 * RETURN 处兜底直接应用。
 */
@Mixin(ServerPlayerGameMode.class)
public class ICPMDurabilityBreakForgeMixin {

    @Shadow
    private ServerPlayer player;

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z", at = @At("HEAD"))
    private void icpm$beforeDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;

        ItemStack heldItem = player.getMainHandItem();
        if (heldItem.isEmpty() || !heldItem.isDamageableItem()) return;
        if (!ICPMToolProperties.isICPMTool(heldItem)) return;

        Level level = player.level();
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) return;

        float hardness = ICPMBlockHardness.get(level, pos, state);
        float blockDecay = ICPMToolProperties.getBlockDecayRate(heldItem, state);
        if (blockDecay <= 0f) blockDecay = 1.0f;

        int cost = ICPMDurability.calculateBlockDecay(hardness, blockDecay);
        ICPMMixinShared.setPendingBreakCost(cost);
    }

    @Inject(method = "destroyBlock(Lnet/minecraft/core/BlockPos;)Z", at = @At("RETURN"))
    private void icpm$afterDestroyBlock(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (player == null) return;

        Boolean success = cir.getReturnValue();
        if (success == null || !success) {
            ICPMMixinShared.clearPendingBreakCost();
            return;
        }

        ItemStack heldItem = player.getMainHandItem();
        if (heldItem.isEmpty() || !heldItem.isDamageableItem()) return;

        Integer pendingCost = ICPMMixinShared.getPendingBreakCost();
        if (pendingCost != null) {
            ICPMMixinShared.clearPendingBreakCost();
            applyIcpmDurabilityCost(heldItem, pendingCost, player);
        }
    }

    @Unique
    private void applyIcpmDurabilityCost(ItemStack stack, int cost, ServerPlayer player) {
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
