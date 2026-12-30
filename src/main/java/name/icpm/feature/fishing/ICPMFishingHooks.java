package name.icpm.feature.fishing;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.passive.AbstractHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 钓鱼限制 · 抛竿条件（判决源 {@code EntityPlayer.canCastFishingRod()}）：
 * <pre>
 *   if (fishEntity != null) return false;        // 已有浮漂 → 走原版收线分支
 *   if (riding instanceof Boat/Horse) return true;// 船 / 马背恒允许
 *   if (!onGround || inLiquid) return false;      // 悬空 / 泡在液体
 *   return !headBlock.isLiquid();                // 头部方块是液体则拒绝
 * </pre>
 *
 * 注入点：{@code ItemFishingRod.onItemRightClick} 的 HEAD_CANCEL_WITH_VALUE —— 返回
 * 非 null（ActionResult.FAIL）即取消原版并拒绝抛竿；返回 null 放行原版（收线 / 正常抛竿）。
 */
public final class ICPMFishingHooks {

    private ICPMFishingHooks() {
    }

    /** HEAD_CANCEL_WITH_VALUE：返回 null 放行，返回非 null 取消并拒绝。 */
    public static ActionResult<ItemStack> onItemRightClick(ItemFishingRod rod,
                                                           World world,
                                                           EntityPlayer player,
                                                           EnumHand hand) {
        // 已有浮漂 → 走原版收线分支，绝不拦截
        if (player.fishEntity != null) {
            return null;
        }
        // 骑船 / 骑马恒允许（船上抛竿是 MITE 主要钓鱼方式）
        Entity riding = player.getRidingEntity();
        if (riding instanceof EntityBoat || riding instanceof AbstractHorse) {
            return null;
        }
        // 悬空 / 泡在液体里 → 不可抛
        if (!player.onGround || player.isInWater()) {
            return fail(player, hand);
        }
        // 头部方块为液体 → 不可抛
        BlockPos head = player.getPosition().up();
        IBlockState headState = world.getBlockState(head);
        Material headMat = headState.getBlock().getMaterial(headState);
        if (headMat.isLiquid()) {
            return fail(player, hand);
        }
        return null; // 允许抛竿
    }

    private static ActionResult<ItemStack> fail(EntityPlayer player, EnumHand hand) {
        return new ActionResult<>(EnumActionResult.FAIL, player.getHeldItem(hand));
    }
}
