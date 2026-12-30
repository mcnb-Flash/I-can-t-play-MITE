package name.icpm.feature.farming;

import net.minecraft.block.BlockReed;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * ICPM 甘蔗生长（R196 {@code BlockReed.updateTick} 忠实移植）。
 *
 * 对应 1.20.1 端 {@code SugarCaneBlockForgeMixin}（注入 SugarCaneBlock.randomTick）。
 *
 * <p><b>R196 生长条件</b>（1.20.1 端同源，三条全满足才长）：
 * <ol>
 *   <li>温度概率：{@code growthChance = 0.2 × clamp(temperature - 0.2, 0, 1)}，随机值 ≥ 概率则不长；</li>
 *   <li>光照 15（白天露天约等于满亮度）；</li>
 *   <li>上方为空气且整株高度 &lt; 3。</li>
 * </ol>
 */
public final class ICPMSugarCaneHooks {

    /** R196：最大株高 */
    private static final int MAX_HEIGHT = 3;

    /** R196：生长所需光照 */
    private static final int REQUIRED_LIGHT = 15;

    public ICPMSugarCaneHooks() {
    }

    /**
     * 钩子（HEAD_CANCEL_IF，注入 BlockReed.updateTick(World, BlockPos, IBlockState, Random)）：
     * true = 取消本次原版生长（即 R196 条件下不长）。
     */
    public static boolean onUpdateTick(BlockReed reed, World world, BlockPos pos, IBlockState state, Random random) {
        if (world == null || pos == null || random == null) {
            return true;
        }
        // 1) 温度概率
        float temperature = world.getBiome(pos).getTemperature(pos);
        float growthChance = 0.2F * Math.max(0.0F, Math.min(1.0F, temperature - 0.2F));
        if (growthChance <= 0.0F || random.nextFloat() >= growthChance) {
            return true;
        }
        // 2) 光照 15
        if (world.getLight(pos.up()) < REQUIRED_LIGHT) {
            return true;
        }
        // 3) 上方为空气、整株高度 < 3
        if (!world.isAirBlock(pos.up())) {
            return true;
        }
        int height = 1;
        while (world.getBlockState(pos.down(height)).getBlock() == reed) {
            ++height;
        }
        return height >= MAX_HEIGHT;
    }

    /** R196 温度概率公式（自检用） */
    public static float growthChance(float temperature) {
        return 0.2F * Math.max(0.0F, Math.min(1.0F, temperature - 0.2F));
    }

    public static int getMaxHeight() {
        return MAX_HEIGHT;
    }
}
