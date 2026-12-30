package name.icpm.mixin;

import name.icpm.ICPMItems;
import name.icpm.common.ICPMEnchantEffects;
import name.icpm.common.ICPMFarmlandFertility;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 鸭嘴锄 (Mattock) 多功能工具 Mixin（Forge 1.20.1）。
 *
 * <p>基于 ICPM R196：鸭嘴锄兼具铲子+锄头功能。本 Mixin 拦截 {@code ShovelItem.useOn}，
 * 当手持 ICPM 鸭嘴锄右键泥土/草方块（朝上表面）时执行耕地逻辑（与锄头一致），
 * 并：肥沃附魔加肥力、消耗 50 点耐久。Forge 1.20.1 的 {@code hurtAndBreak} 为
 * (int, LivingEntity, Consumer) 三参重载（无 1.21.x 的 EquipmentSlot 重载），故末参传空 Consumer。
 */
@Mixin(ShovelItem.class)
public abstract class MattockHoeForgeMixin {

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void icpm$mattockHoeAction(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        ItemStack stack = context.getItemInHand();
        if (!isMattock(stack)) {
            return;
        }

        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        Direction direction = context.getClickedFace();

        if (level.isClientSide() || player == null) {
            return;
        }

        BlockState state = level.getBlockState(pos);

        // 只有当右键泥土或草方块时才执行锄头耕地逻辑
        if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)) {
            // 检查是否对着方块的上面（否则铲子会制作草径）
            if (direction != Direction.UP) {
                return;
            }

            // 模拟锄头的耕地行为
            BlockState farmlandState = Blocks.FARMLAND.defaultBlockState();

            // 在服务器端执行
            if (level instanceof ServerLevel) {
                level.setBlockAndUpdate(pos, farmlandState);

                // 肥沃附魔：战锄锄地成功后给耕地增加肥力（与锄头一致）
                int fertilityLvl = ICPMEnchantEffects.INSTANCE.level(level, stack, "fertility");
                if (fertilityLvl > 0) {
                    ICPMFarmlandFertility.INSTANCE.add(level.dimension(), pos, fertilityLvl);
                }

                // ICPM规则：锄地一次消耗50点耐久（1.20.1 无 EquipmentSlot 重载，末参传空 Consumer）
                stack.hurtAndBreak(50, player, (LivingEntity p) -> {});

                // 返回成功
                cir.setReturnValue(InteractionResult.SUCCESS);
            }
        }
    }

    /** 判断物品是否为鸭嘴锄（Forge Kotlin object 经 INSTANCE.getter 取 Item） */
    private static boolean isMattock(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        var item = stack.getItem();
        return item == ICPMItems.INSTANCE.getSILVER_MATTOCK().get()
                || item == ICPMItems.INSTANCE.getANCIENT_METAL_MATTOCK().get()
                || item == ICPMItems.INSTANCE.getMITHRIL_MATTOCK().get()
                || item == ICPMItems.INSTANCE.getADAMANTIUM_MATTOCK().get();
    }
}
