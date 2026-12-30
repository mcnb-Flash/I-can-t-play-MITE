package name.icpm.mixin;

import name.icpm.ICPMItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 空碗交互（1.6.4 ItemBowl.onItemRightClick 移植）。
 *
 * <p>手持原版空碗（minecraft:bowl）右键水源：取水 → 变为水碗（icpm:water_bowl）。
 * 原版碗只是普通 Item，无此行为；注入 Item.use 仅对 BOWL 生效。
 * 1.20.1 适配：无 Item.getPlayerPOVHitResult 便捷方法，改用 getEyePosition() + getViewVector(1.0f)
 * + 常数触及距离(5.0) 手动构造 ClipContext（SOURCE_ONLY），等价 Fabric 版本视线射线。
 */
@Mixin(Item.class)
public abstract class ICPMBowlUseForgeMixin {

    @Inject(method = "use", at = @At("HEAD"), cancellable = true)
    private void icpm$bowlPickupWater(Level level, Player player, InteractionHand hand,
                                      CallbackInfoReturnable<InteractionResultHolder<ItemStack>> cir) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(Items.BOWL)) {
            return;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0f);
        double reach = 5.0;
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(reach)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (!level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos.relative(hit.getDirection()), hit.getDirection(), stack)) {
            return;
        }
        FluidState fluidState = level.getFluidState(pos);
        if (!fluidState.isSource() || fluidState.getType() != Fluids.WATER) {
            return;
        }
        if (!level.isClientSide()) {
            player.playSound(SoundEvents.GENERIC_SPLASH, 1.0f, 1.0f);
        }
        ItemStack result = new ItemStack(ICPMItems.INSTANCE.getWATER_BOWL().get());
        ItemStack transformed = ItemUtils.createFilledResult(stack, player, result);
        player.setItemInHand(hand, transformed);
        cir.setReturnValue(InteractionResultHolder.success(transformed));
    }
}
