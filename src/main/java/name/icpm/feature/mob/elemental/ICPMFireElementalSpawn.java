package name.icpm.feature.mob.elemental;

import java.util.Random;

import net.minecraft.block.BlockLiquid;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 火元素唯一的出生入口：静止岩浆方块的随机 tick。
 *
 * <p>判决源 {@code BlockStationary.java:43-66}（{@code updateTick} 的 lava 分支开头）：
 * <pre>
 * int rarity = world.hasSkylight() ? 16 + y : 16;              // 有天空光照时概率再稀释
 * if (rand.nextInt(rarity) == 0 &amp;&amp; 16 格内火元素 &lt; 2) {
 *     boolean spawn = false;
 *     if (isTheNether() &amp;&amp; 下方不是岩浆 &amp;&amp; 自身是岩浆 &amp;&amp; 上方是空气 &amp;&amp; rand.nextInt(4) == 0) {
 *         if (!isFullLavaBlock(x, y, z, false))  spawn = isPlayerNearby(..., 64);
 *         else if (rand.nextInt(4) == 0)          spawn = isPlayerNearby(..., 16);
 *     }
 *     if (!spawn &amp;&amp; rand.nextInt(16) == 0) {
 *         spawn = isFullLavaBlock(x, y+1, z, true) &amp;&amp; 空气(y+2) &amp;&amp; 空气(y+3) &amp;&amp; isPlayerNearby(..., 16);
 *     }
 *     if (spawn) { 生成于 (x+0.5, y+0.1, z+0.5) }
 * }
 * </pre>
 *
 * <p>这就是「刷新概率小」的典型：<b>主世界要连过 1/(16+y) 与 1/16 两道骰子，下界还要再过 1/4</b>，
 * 但它仍然是火元素存在的唯一方式，必须照抄，不能因为「几乎刷不出来」就省掉。
 *
 * <p>平台映射：{@code hasSkylight()} → {@code world.provider.hasSkyLight()}；
 * {@code isTheNether()} → 维度 −1；{@code isPlayerNearby}（{@code World.java:4240-4248}）
 * → {@code isAnyPlayerWithinRangeAt}；{@code BlockFluid.isFullLavaBlock}
 * （{@code BlockFluid.java:382-394}：metadata == 0 且是岩浆）→ {@link #isFullLavaBlock}。
 */
public final class ICPMFireElementalSpawn {

    private ICPMFireElementalSpawn() {
    }

    /** R196 {@code BlockFluid.isFullLavaBlock}。 */
    public static boolean isFullLavaBlock(World world, BlockPos pos, boolean includeMovingLava) {
        IBlockState state = world.getBlockState(pos);
        if (state.getMaterial() != Material.LAVA) {
            return false;
        }
        if (state.getValue(BlockLiquid.LEVEL) != 0) {
            return false;
        }
        return includeMovingLava || state.getBlock() == Blocks.LAVA;
    }

    /** 由 {@code BlockStaticLiquid.updateTick} 的 HEAD 注入调用。返回是否生成了火元素。 */
    public static boolean trySpawn(World world, BlockPos pos, Random rand) {
        if (world.isRemote) {
            return false;
        }
        if (world.getBlockState(pos).getMaterial() != Material.LAVA) {
            return false;
        }
        int x = pos.getX();
        int y = pos.getY();
        int z = pos.getZ();
        int rarity = world.provider.hasSkyLight() ? 16 + y : 16;
        if (rand.nextInt(rarity) != 0) {
            return false;
        }
        AxisAlignedBB area = new AxisAlignedBB(pos).grow(16.0D);
        if (world.getEntitiesWithinAABB(EntityFireElemental.class, area).size() >= 2) {
            return false;
        }

        boolean spawn = false;
        if (world.provider.getDimension() == -1
                && world.getBlockState(pos.down()).getMaterial() != Material.LAVA
                && world.isAirBlock(pos.up())
                && rand.nextInt(4) == 0) {
            if (!isFullLavaBlock(world, pos, false)) {
                spawn = world.isAnyPlayerWithinRangeAt(x + 0.5D, y + 0.5D, z + 0.5D, 64.0D);
            } else if (rand.nextInt(4) == 0) {
                spawn = world.isAnyPlayerWithinRangeAt(x + 0.5D, y + 0.5D, z + 0.5D, 16.0D);
            }
        }
        if (!spawn && rand.nextInt(16) == 0) {
            spawn = isFullLavaBlock(world, pos.up(), true)
                    && world.isAirBlock(pos.up(2))
                    && world.isAirBlock(pos.up(3))
                    && world.isAnyPlayerWithinRangeAt(x + 0.5D, y + 0.5D, z + 0.5D, 16.0D);
        }
        if (!spawn) {
            return false;
        }

        EntityFireElemental fireElemental = new EntityFireElemental(world);
        fireElemental.setLocationAndAngles(x + 0.5D, y + 0.1D, z + 0.5D, 0.0F, 0.0F);
        world.spawnEntity(fireElemental);
        return true;
    }
}
