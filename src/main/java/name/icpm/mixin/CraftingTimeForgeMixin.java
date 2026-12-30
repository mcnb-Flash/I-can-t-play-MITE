package name.icpm.mixin;

import name.icpm.common.EnumQuality;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 合成时间机制 — 工作台品质切换交互（Forge 1.20.1）。
 *
 * 基于品质的合成时间计算公式在 CraftingTimeHelper（1.20.1 已移植为纯 Java）。
 * 本 mixin 实现 ICPM 工作台交互：手持带品质物品右键工作台 → 切换品质
 * （最高档回绕到最低，对齐 Fabric 实现；1.20.1 交互方法为 use 而非 1.21 的 useWithoutItem）。
 */
@Mixin(CraftingTableBlock.class)
public class CraftingTimeForgeMixin {

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void icpm$onUse(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> cir) {
        if (level.isClientSide()) {
            return;
        }

        ItemStack heldItem = player.getMainHandItem();
        CompoundTag tag = heldItem.getTag();
        if (!heldItem.isEmpty() && tag != null && tag.contains("quality")) {
            EnumQuality currentQuality = EnumQuality.Companion.fromOrdinal(tag.getByte("quality"));
            EnumQuality next = currentQuality.next();
            if (next == null) {
                // 已达最高品质，循环回绕到最低品质（ICPM 品质循环）
                next = EnumQuality.WRETCHED;
            }
            heldItem.getOrCreateTag().putByte("quality", (byte) next.ordinal());
            player.displayClientMessage(
                    Component.literal("品质已切换为: " + next.getDescriptor()),
                    true
            );
            cir.setReturnValue(InteractionResult.SUCCESS);
        }
    }
}
