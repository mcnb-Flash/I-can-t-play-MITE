package name.icpm.feature.food;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import name.icpm.ICPM;
import name.icpm.feature.farming.ICPMBlocks;

/**
 * R196 {@code Item.onion}（{@code Item.java:508}）：
 * {@code new ItemSeedFood(931, 1, 1, false, true, Block.onions.blockID, Block.tilledField.blockID, "onion")}。
 *
 * <p>它是<b>双重身份</b>物品：既是种子（{@code ItemSeedFood extends ItemFood}，右键耕地种下），
 * 又是食物（1 饱腹 / 1 营养 / 含植化素）。
 *
 * <p>1.12.2 没有"既能种又能吃"的原版基类，所以这里继承 {@link ItemFood}（拿到"吃"的整套流程），
 * 再覆写 {@link #onItemUse} 接住"点在耕地上就种"的分支。调用顺序正好是
 * 1.12.2 的 {@code onItemUse} 先于 {@code onItemRightClick}，与 R196
 * {@code ItemSeedFood.hasIngestionPriority() == false}（优先种植、其次进食）一致。
 *
 * <p>点在耕地上但种不下（上方被占）时返回 {@code SUCCESS} 而不种：对应 R196 的
 * {@code player.cancelRightClick()}——把这次右键吃掉，避免"想种结果啃了一口洋葱"。
 */
public class ItemICPMOnion extends ItemFood {

    public ItemICPMOnion() {
        // 数值在 ICPMFoodValues 表里（icpm:onion），构造参数只是占位
        super(0, 0.0F, false);
        setRegistryName("icpm:onion");
        setTranslationKey("onion");
        setMaxStackSize(64);
        setCreativeTab(ICPM.CREATIVE_TAB);
    }

    /** {@code ItemSeeds.onItemRightClick}（R196）的种植分支。 */
    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World worldIn, BlockPos pos, EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        IBlockState clicked = worldIn.getBlockState(pos);
        if (clicked.getBlock() != Blocks.FARMLAND) {
            return EnumActionResult.PASS; // 不是耕地 → 交给 onItemRightClick 去"吃"
        }
        BlockPos above = pos.up();
        if (facing != EnumFacing.UP
                || !worldIn.isAirBlock(above)
                || !player.canPlayerEdit(above, facing, stack)) {
            // R196：点在耕地上但种不下 → cancelRightClick（吃掉这次右键，不进食）
            return EnumActionResult.SUCCESS;
        }
        if (!worldIn.isRemote) {
            worldIn.setBlockState(above, ICPMBlocks.ONIONS.getDefaultState());
            worldIn.playSound(null, above, SoundEvents.BLOCK_GRASS_PLACE, SoundCategory.BLOCKS,
                    0.8F, 0.8F + worldIn.rand.nextFloat() * 0.4F);
            stack.shrink(1);
        }
        return EnumActionResult.SUCCESS;
    }
}
