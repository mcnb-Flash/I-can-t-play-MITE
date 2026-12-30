package name.icpm.feature.food;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.Event;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * 空碗 / 水碗的右键交互（R196 {@code ItemBowl.onItemRightClick}，{@code ItemBowl.java:57-106}）。
 *
 * <p>为什么必须有这一段：{@link ICPMFoodRecipes} 里八条汤/煲类配方都要 {@code icpm:bowl_water}，
 * 而 R196 的 {@code bowlWater} 不是合成出来的，是<b>空碗对着水右键</b>装出来的。
 * 缺了这一步，整条汤类合成链从源头就断了。
 *
 * <p>对应关系：
 * <ul>
 *   <li>空碗 + 命中方块是水 / 命中面的邻块是水 → 变成水碗
 *       （{@code ItemBowl.java:64-71}，用 {@code convertOneOfHeldItem} 换一个）；</li>
 *   <li>水碗 + 邻块是火 → 灭火，水碗变回空碗
 *       （{@code ItemBowl.java:74-82}，{@code world.douseFire}）。</li>
 * </ul>
 *
 * <p><b>未做</b>：水碗右键作物/农田催熟（R196 {@code BlockFarmland.fertilize}）。1.12.2 的
 * {@code BlockFarmland} 没有对应方法，等价实现要另起一套"用水浇灌加速作物"的机制，
 * 属于农业子系统而不是营养子系统，这里不混进来。
 */
public final class ICPMBowlInteraction {

    private ICPMBowlInteraction() {
    }

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player == null || player.isSpectator()) {
            return;
        }
        ItemStack held = player.getHeldItem(event.getHand());
        if (held.isEmpty()) {
            return;
        }
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        EnumFacing face = event.getFace();
        BlockPos neighbor = face == null ? pos : pos.offset(face);

        if (held.getItem() == Items.BOWL) {
            if (!isWater(world, pos) && !isWater(world, neighbor)) {
                return;
            }
            if (!world.isRemote) {
                replaceHeld(player, event.getHand(), held, new ItemStack(ICPMFoodItems.BOWL_WATER));
            }
            consume(event);
            return;
        }

        if (held.getItem() == ICPMFoodItems.BOWL_WATER) {
            BlockPos firePos = isFire(world, neighbor) ? neighbor : (isFire(world, pos) ? pos : null);
            if (firePos == null) {
                return;
            }
            if (!world.isRemote) {
                // R196 world.douseFire：本端直接清掉这一格火
                world.setBlockToAir(firePos);
                replaceHeld(player, event.getHand(), held, new ItemStack(Items.BOWL));
            }
            consume(event);
        }
    }

    private static boolean isWater(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return state.getMaterial() == Material.WATER;
    }

    private static boolean isFire(World world, BlockPos pos) {
        return world.getBlockState(pos).getBlock() == Blocks.FIRE;
    }

    /**
     * R196 {@code convertOneOfHeldItem}：把手上那一个换成新物品。
     * 创造模式不扣数量（原方法在创造模式下恒定返回同一堆叠）。
     */
    private static void replaceHeld(EntityPlayer player, net.minecraft.util.EnumHand hand,
                                    ItemStack held, ItemStack product) {
        if (player.capabilities.isCreativeMode) {
            if (!player.inventory.addItemStackToInventory(product)) {
                player.dropItem(product, false);
            }
            return;
        }
        held.shrink(1);
        if (held.isEmpty()) {
            player.setHeldItem(hand, product);
        } else if (!player.inventory.addItemStackToInventory(product)) {
            player.dropItem(product, false);
        }
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setUseBlock(Event.Result.DENY);
        event.setUseItem(Event.Result.DENY);
        event.setCanceled(true);
    }
}
