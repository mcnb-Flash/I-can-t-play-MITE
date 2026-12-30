package name.icpm.feature.livestock;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockMushroom;
import net.minecraft.block.BlockStem;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import name.icpm.feature.farming.ICPMFertilizedFarmland;
import name.icpm.feature.sleep.ICPMSleepRules;

/**
 * R196 的肥料（{@code Item.manure} / {@code ItemManure}）。
 *
 * <p><b>判决源</b>：1.6.4-MITE {@code ItemManure.java:35-95 tryFertilizeBlock}。</p>
 *
 * <p>与骨粉的区别（这也是它必须单独做的原因）：</p>
 * <ul>
 *   <li>骨粉直接催熟作物，肥料<b>只给耕地打「已施肥」标记</b>
 *       （{@code BlockFarmland.java:239-251}），作物生长速度由耕地标记决定（{@code ×1.5}，
 *       {@code BlockCrops.java:185-187}），而且还能让耕地<b>不怕踩</b>（{@code BlockFarmland.java:116}）；</li>
 *   <li>肥料能让蘑菇<b>分阶段</b>长大：每次成功 +1 阶段（0~3），满 3 才长成巨型蘑菇
 *       （{@code BlockMushroom.java:169-201}）。而且是<b>50% 概率</b>才推进一级
 *       —— 所以一个蘑菇平均要喂 8 次；</li>
 *   <li>蘑菇的位置规则很严：红蘑菇必须长在<b>草方块上且露天</b>，
 *       棕蘑菇必须长在<b>菌丝上且不露天</b>，否则直接失败、不消耗肥料。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：
 * <ul>
 *   <li>R196 的 {@code world.blockFX(EnumBlockFX.manure, ...)} 是专用棕色粒子；
 *       1.12.2 的 {@code EnumParticleTypes} 是枚举、不能扩展，要自建需注册
 *       {@code IParticleFactory} + 贴图，暂用 {@code HAPPY_VILLAGER} 表示「施肥成功」，
 *       记录为待补（不当作已实现）。</li>
 *   <li>{@code isOutdoors} 复用床机制里那份 R196 的 7×7 BFS 实现，语义一致。</li>
 * </ul>
 */
public class ICPMItemManure extends Item {

    /** R196 {@code ItemManure.java:66}：蘑菇每次成功只 50% 概率推进一级。 */
    private static final float MUSHROOM_GROW_CHANCE = 0.5f;

    @Override
    public EnumActionResult onItemUse(EntityPlayer player, World world, BlockPos pos, net.minecraft.util.EnumHand hand,
                                      EnumFacing facing, float hitX, float hitY, float hitZ) {
        ItemStack stack = player.getHeldItem(hand);
        if (stack.isEmpty()) {
            return EnumActionResult.PASS;
        }
        // 客户端必须乐观返回 SUCCESS，否则 1.12.2 不会把这次使用发包给服务端，
        // 服务端也就不会执行施肥（原版 Item 的通行做法）。
        if (world.isRemote) {
            return EnumActionResult.SUCCESS;
        }
        if (tryFertilize(world, pos, facing, player)) {
            stack.shrink(1);
            return EnumActionResult.SUCCESS;
        }
        return EnumActionResult.PASS;
    }

    /** R196 {@code ItemManure.tryFertilizeBlock} 的逐条对照实现。 */
    private boolean tryFertilize(World world, BlockPos pos, EnumFacing face, EntityPlayer player) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();

        if (block instanceof BlockMushroom) {
            Block below = world.getBlockState(pos.down()).getBlock();
            // 蘑菇下面竟然是耕地 —— R196 会把它当成「给耕地施肥」
            if (below == Blocks.FARMLAND) {
                return tryFertilize(world, pos.down(), EnumFacing.UP, player);
            }
            if (!fitsMushroomSpot(world, pos, block)) {
                return false;
            }
            boolean grew = world.rand.nextFloat() < MUSHROOM_GROW_CHANCE
                    && fertilizeMushroom(world, pos, player);
            if (grew) {
                spawnManureParticles(world, pos);
            }
            return true; // R196：即便这 50% 没中，肥料照样消耗
        }
        if (block instanceof BlockCrops || block instanceof BlockStem) {
            return tryFertilize(world, pos.down(), EnumFacing.UP, player);
        }
        // 草方块顶面 + 上方是红蘑菇 → 转给那颗蘑菇
        if (block == Blocks.GRASS && face == EnumFacing.UP
                && world.getBlockState(pos.up()).getBlock() == Blocks.RED_MUSHROOM) {
            return tryFertilize(world, pos.up(), EnumFacing.UP, player);
        }
        // 菌丝顶面 → R196 BlockMycelium.fertilize：只对上方棕蘑菇生效
        if (block == Blocks.MYCELIUM && face == EnumFacing.UP) {
            if (world.getBlockState(pos.up()).getBlock() != Blocks.BROWN_MUSHROOM) {
                return false;
            }
            fertilizeMushroom(world, pos.up(), player);
            spawnManureParticles(world, pos.up());
            return true;
        }
        if (block == Blocks.FARMLAND) {
            if (face != EnumFacing.UP) {
                return false;
            }
            // R196 BlockFarmland.fertilize：已施肥就返回 false（不消耗肥料）
            if (ICPMFertilizedFarmland.isFertilized(world, pos)) {
                return false;
            }
            ICPMFertilizedFarmland.setFertilized(world, pos, true);
            return true;
        }
        return false;
    }

    /**
     * R196 {@code tryGrowGiantMushroom} 的位置前置：能生存 + 红蘑菇要草方块+露天、
     * 棕蘑菇要菌丝+不露天。<b>不满足就整次失败、不消耗肥料。</b>
     */
    private boolean fitsMushroomSpot(World world, BlockPos pos, Block block) {
        IBlockState state = world.getBlockState(pos);
        if (!(block instanceof BlockMushroom)) {
            return false;
        }
        if (!((BlockMushroom) block).canBlockStay(world, pos, state)) {
            return false;
        }
        Block below = world.getBlockState(pos.down()).getBlock();
        boolean outdoors = ICPMSleepRules.isOutdoors(world, pos);
        if (block == Blocks.RED_MUSHROOM) {
            return below == Blocks.GRASS && outdoors;
        }
        if (block == Blocks.BROWN_MUSHROOM) {
            return below == Blocks.MYCELIUM && !outdoors;
        }
        return true;
    }

    /**
     * R196 {@code BlockMushroom.fertilizeMushroom → tryGrowGiantMushroom}：
     * 阶段 +1；未满 3 只涨阶段，满 3 才 {@code setBlockToAir} 并生成长成巨型蘑菇
     * （失败则把蘑菇放回去）。
     */
    private boolean fertilizeMushroom(World world, BlockPos pos, EntityPlayer player) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (!(block instanceof BlockMushroom) || !fitsMushroomSpot(world, pos, block)) {
            return false;
        }
        int stage = ICPMMushroomGrowth.incrementGrowth(world, pos);
        if (stage < ICPMMushroomGrowth.MAX_GROWTH) {
            return true; // 还没熟，只涨阶段
        }
        ICPMMushroomGrowth.clear(world, pos);
        // 1.12.2 的 BlockMushroom.generateBigMushroom 与 R196 tryGrowGiantMushroom 逐句同构：
        // setBlockToAir → WorldGenBigMushroom.generate → 失败则 setBlockState(原状态, 3) 放回并返回 false。
        // （1.12.2 的 IGrowable.grow 返回 void，拿不到成败，所以这里直接调它。）
        return ((BlockMushroom) block).generateBigMushroom(world, pos, state, world.rand);
    }

    /**
     * R196 {@code ItemManure.particleEffect} 的替代。
     *
     * <p>原文用专用 {@code EnumParticle.manure}（棕色小颗粒）；1.12.2 无该粒子，
     * 这里先用原版「村民高兴」粒子表示施肥成功，<b>属未完成项</b>，不是等价实现。</p>
     */
    private void spawnManureParticles(World world, BlockPos pos) {
        // 服务端的 World.spawnParticle 是空实现，必须走 WorldServer 才会广播给周围玩家
        if (world instanceof net.minecraft.world.WorldServer) {
            ((net.minecraft.world.WorldServer) world).spawnParticle(EnumParticleTypes.VILLAGER_HAPPY,
                    pos.getX() + 0.5D, pos.getY() + 0.7D, pos.getZ() + 0.5D,
                    6, 0.35D, 0.25D, 0.35D, 0.0D);
        }
    }
}
