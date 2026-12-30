package name.icpm.feature.farming;

import net.minecraft.block.Block;
import net.minecraft.block.BlockCrops;
import net.minecraft.block.BlockFarmland;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 作物生长的全部数值规则（1.12.2 端集中实现）。
 *
 * <p><b>判决源（唯一）</b>：{@code BlockCrops.java:80-196}（updateTick + getGrowthRate）、
 * {@code BlockGrowingPlant.java:24-95}（修正项基类）、{@code BlockFarmland.java:139-160}
 * （{@code isWaterNearby}）。1.6.4 MITE 反编译。
 *
 * <p><b>为什么单独抽一个类</b>：这些规则原本散在 {@code getGrowthRate} 里与 {@code BlockCrops}
 * 的实例方法强耦合，而 1.12.2 的 {@code BlockCrops.getGrowthChance} 只是原版公式，
 * 缺少 MITE 的五项额外修正。抽成纯函数后 growthRate 的每一项都能对着 R196 逐行比对，
 * 也便于日志自检。
 *
 * <p><b>与 1.12.2 原版 {@code getGrowthChance} 的关系</b>：
 * R196 的 {@code getGrowthRate} 前半段（1.0 起累加 3×3 耕地权重、行植 /2）与原版
 * {@code getGrowthChance} <b>逐行一致</b>，后半段是 MITE 追加的五项修正。因此本类
 * <b>不调用</b> {@code getGrowthChance}，而是自行完整实现 —— 原实现里"再乘一次行植因子"
 * 的重复惩罚（0.5×0.5）正是这样产生的。
 */
public final class ICPMMiteCropRules {

    /** R196 {@code BlockGrowingPlant.getGlobalGrowthRateModifierFromMITE()} = 0.25。 */
    public static final float GLOBAL_GROWTH_MODIFIER = 0.25F;

    /** R196 {@code BlockCrops.getLowestOptimalTemperature()} = 0.8。 */
    public static final float LOWEST_OPTIMAL_TEMPERATURE = 0.8F;

    /** R196 {@code BlockCrops.getHighestOptimalTemperature()} = 1.2。 */
    public static final float HIGHEST_OPTIMAL_TEMPERATURE = 1.2F;

    /** R196 {@code BlockGrowingPlant.getTemperatureTolerance()} = 1.0。 */
    public static final float TEMPERATURE_TOLERANCE = 1.0F;

    /**
     * R196 {@code BlockGrowingPlant.getMinAllowedLightValueForGrowth()} 与
     * {@code getMaxAllowedLightValueForGrowth()} 均为 15 —— 作物只在<b>满亮度</b>下生长。
     */
    public static final int REQUIRED_LIGHT_LEVEL = 15;

    private ICPMMiteCropRules() {
    }

    /**
     * R196 {@code BlockGrowingPlant.getTemperatureGrowthRateModifier(float)}：
     * 落在最优区间内返回 1.0；否则按 {@code max(1 - 差值/容差, 0)} 线性衰减。
     */
    public static float temperatureModifier(float temperature) {
        float delta;
        if (temperature < LOWEST_OPTIMAL_TEMPERATURE) {
            delta = LOWEST_OPTIMAL_TEMPERATURE - temperature;
        } else if (temperature > HIGHEST_OPTIMAL_TEMPERATURE) {
            delta = temperature - HIGHEST_OPTIMAL_TEMPERATURE;
        } else {
            return 1.0F;
        }
        return Math.max(1.0F - delta / TEMPERATURE_TOLERANCE, 0.0F);
    }

    /**
     * R196 {@code BlockGrowingPlant.getProximityGrowthRateModifier}：
     * <ul>
     *   <li>四邻同类 ≥2 → 1.0；</li>
     *   <li>四邻同类 =0 → 0.5（孤立重罚）；</li>
     *   <li>=1 且该方向上再远一格有同类（连成一条线）→ 1.0；</li>
     *   <li>=1 但只是孤立相邻 → 0.75。</li>
     * </ul>
     * 注意这与原版"行植"的 /2 不是同一件事：原版判的是 4 邻/对角，MITE 额外加了这条线性判定。
     */
    public static float proximityModifier(World world, BlockPos pos, Block block) {
        boolean north = world.getBlockState(pos.north()).getBlock() == block;
        boolean east = world.getBlockState(pos.east()).getBlock() == block;
        boolean south = world.getBlockState(pos.south()).getBlock() == block;
        boolean west = world.getBlockState(pos.west()).getBlock() == block;
        int count = (north ? 1 : 0) + (east ? 1 : 0) + (south ? 1 : 0) + (west ? 1 : 0);
        if (count > 1) {
            return 1.0F;
        }
        if (count == 0) {
            return 0.5F;
        }
        if (north && (world.getBlockState(pos.north(2)).getBlock() == block
                || world.getBlockState(pos.north().east()).getBlock() == block
                || world.getBlockState(pos.north().west()).getBlock() == block)) {
            return 1.0F;
        }
        if (east && (world.getBlockState(pos.east().north()).getBlock() == block
                || world.getBlockState(pos.east(2)).getBlock() == block
                || world.getBlockState(pos.east().south()).getBlock() == block)) {
            return 1.0F;
        }
        if (south && (world.getBlockState(pos.south().east()).getBlock() == block
                || world.getBlockState(pos.south(2)).getBlock() == block
                || world.getBlockState(pos.south().west()).getBlock() == block)) {
            return 1.0F;
        }
        if (west && (world.getBlockState(pos.west().north()).getBlock() == block
                || world.getBlockState(pos.west().south()).getBlock() == block
                || world.getBlockState(pos.west(2)).getBlock() == block)) {
            return 1.0F;
        }
        return 0.75F;
    }

    /**
     * R196 {@code BlockGrowingPlant.isLightLevelSuitableForGrowth}：
     * {@code blv >= 15 && blv <= 15}，即<b>严格等于 15</b>。
     *
     * <p>口径说明：R196 的 {@code World.getBlockLightValue} 底层是
     * {@code Chunk.getBlockLightValue(x,y,z,skylightSubtracted)} =
     * {@code max(blockLight, skyLight - skylightSubtracted)}（含天光、随昼夜变化），
     * 与 1.12.2 {@code World.getLight(BlockPos)} 的 {@code Chunk.getLightSubtracted} 同义，
     * 故 1.12.2 侧直接用 {@code world.getLight(pos)} 取值，语义一致。
     */
    public static boolean isLightLevelSuitableForGrowth(int blockLightValue) {
        return blockLightValue >= REQUIRED_LIGHT_LEVEL && blockLightValue <= REQUIRED_LIGHT_LEVEL;
    }

    /**
     * R196 {@code BlockFarmland.isWaterNearby}：
     * 先扫 {@code x±4 × y..y+1 × z±4} 找水；再扫 {@code x±1 × y..y+1 × z±1} 找雪/雪块/冰
     * （融雪化水也算水源）。
     *
     * @param farmlandPos 耕地坐标（R196 调用处传的是作物下方那格）
     */
    public static boolean isWaterNearby(World world, BlockPos farmlandPos) {
        for (int dx = -4; dx <= 4; ++dx) {
            for (int dy = 0; dy <= 1; ++dy) {
                for (int dz = -4; dz <= 4; ++dz) {
                    if (world.getBlockState(farmlandPos.add(dx, dy, dz)).getMaterial() == Material.WATER) {
                        return true;
                    }
                }
            }
        }
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dy = 0; dy <= 1; ++dy) {
                for (int dz = -1; dz <= 1; ++dz) {
                    Block block = world.getBlockState(farmlandPos.add(dx, dy, dz)).getBlock();
                    if (block == Blocks.SNOW_LAYER || block == Blocks.SNOW || block == Blocks.ICE) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /**
     * R196 {@code BlockCrops.getGrowthRate(World, x, y, z)} 的完整实现。
     *
     * <pre>
     * 下方是耕地且湿度为 0                      → 0（旱死判定的触发条件）
     * base = 1.0
     * base += Σ(3×3 耕地层：耕地 +1，有水 +3；非中心格 /4)
     * base /= 2                                 （对角有同类 或 东西&南北都有同类）
     * base *= 1.5                               （下方耕地已施肥）
     * base *= 温度修正                          （最优 0.8~1.2，容差 1.0）
     * base *= 1.0                               （湿度修正：BlockCrops 恒为 1.0）
     * base *= 0.25                              （MITE 全局减速）
     * base *= 邻近修正                          （0.5 / 0.75 / 1.0）
     * </pre>
     *
     * @return 生长速率（0 表示因缺水不生长）
     */
    public static float growthRate(BlockCrops crop, World world, BlockPos pos) {
        BlockPos below = pos.down();
        IBlockState belowState = world.getBlockState(below);
        boolean onFarmland = belowState.getBlock() == Blocks.FARMLAND;
        if (onFarmland && belowState.getValue(BlockFarmland.MOISTURE) == 0) {
            return 0.0F;
        }

        float rate = 1.0F;
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dz = -1; dz <= 1; ++dz) {
                IBlockState state = world.getBlockState(below.add(dx, 0, dz));
                float add = 0.0F;
                if (state.getBlock() == Blocks.FARMLAND) {
                    add = 1.0F;
                    if (state.getValue(BlockFarmland.MOISTURE) > 0) {
                        add = 3.0F;
                    }
                }
                if (dx != 0 || dz != 0) {
                    add /= 4.0F;
                }
                rate += add;
            }
        }

        boolean xNeighbour = world.getBlockState(pos.west()).getBlock() == crop
                || world.getBlockState(pos.east()).getBlock() == crop;
        boolean zNeighbour = world.getBlockState(pos.north()).getBlock() == crop
                || world.getBlockState(pos.south()).getBlock() == crop;
        boolean diagonal = world.getBlockState(pos.west().north()).getBlock() == crop
                || world.getBlockState(pos.east().north()).getBlock() == crop
                || world.getBlockState(pos.east().south()).getBlock() == crop
                || world.getBlockState(pos.west().south()).getBlock() == crop;
        if (diagonal || (xNeighbour && zNeighbour)) {
            rate /= 2.0F;
        }

        if (onFarmland && ICPMFertilizedFarmland.isFertilized(world, below)) {
            rate *= 1.5F;
        }

        rate *= temperatureModifier(world.getBiome(pos).getTemperature(pos));
        // BlockCrops.getHumidityGrowthRateModifier 恒返回 1.0，此处保留该乘数只为与 R196 语句一一对应
        rate *= 1.0F;
        rate *= GLOBAL_GROWTH_MODIFIER;
        rate *= proximityModifier(world, pos, crop);
        return rate;
    }

    /**
     * R196 各作物的成熟产量 {@code getMatureYield()}：
     * 基类（小麦）恒 1；胡萝卜 / 土豆 / 洋葱为 {@code Math.random() < 0.25 ? 3 : 2}。
     * 1.12.2 新增的甜菜根没有 MITE 对应物，按基类口径给 1（记录口径）。
     */
    public static int matureYield(BlockCrops crop) {
        if (crop instanceof net.minecraft.block.BlockCarrot
                || crop instanceof net.minecraft.block.BlockPotato
                || crop instanceof ICPMOnionBlock) {
            return Math.random() < 0.25D ? 3 : 2;
        }
        return 1;
    }
}
