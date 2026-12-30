package name.icpm.feature.livestock;

import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import name.icpm.feature.sleep.ICPMSleepRules;

/**
 * R196 的 {@code World} 扩展查询，1.12.2 侧没有对应物。
 *
 * <p>判决源：{@code World.java:793-890 getNearestBlockCandidates}、
 * {@code :3774-3777 occupiedByLivingEntity}、{@code :4457-4466 isInRain}、
 * {@code :4676-4700 isAirOrPassableBlock / isBlockFaceFlatAndSolid}。
 *
 * <p>{@code isOutdoors} 与 {@code isAirOrPassableBlock} 已在床机制里移植过，
 * 这里直接复用 {@link ICPMSleepRules}，避免两份实现走偏。
 */
public final class ICPMWorldScan {

    private ICPMWorldScan() {
    }

    /** R196 {@code World.isOutdoors(x, y, z)}。 */
    public static boolean isOutdoors(World world, int x, int y, int z) {
        return ICPMSleepRules.isOutdoors(world, new BlockPos(x, y, z));
    }

    /** R196 {@code World.isAirOrPassableBlock(x, y, z, include_liquid)}。 */
    public static boolean isAirOrPassable(World world, int x, int y, int z, boolean includeLiquid) {
        return ICPMSleepRules.isAirOrPassable(world, new BlockPos(x, y, z), includeLiquid);
    }

    /**
     * R196 {@code World.isInRain(x, y, z)}。
     *
     * <p>1.12.2 的 {@code World.isRainingAt(BlockPos)} 语义一致：正在降水、
     * 能看到天空、降水高度不高于该格、且群系允许降雨（雪群系为 false）。
     * MITE 额外允许血月期间在无降雨群系也算淋雨，取决于本端的血月降雨实现。
     */
    public static boolean isInRain(World world, int x, int y, int z) {
        return world.isRainingAt(new BlockPos(x, y, z));
    }

    /** R196 {@code World.occupiedByLivingEntity(x, y, z)}。 */
    public static boolean occupiedByLivingEntity(World world, int x, int y, int z) {
        List<EntityLiving> list = world.getEntitiesWithinAABB(EntityLiving.class,
                new AxisAlignedBB(x, y, z, x + 1, y + 1, z + 1));
        return !list.isEmpty();
    }

    /**
     * R196 {@code World.isBlockFaceFlatAndSolid(x, y, z, EnumFace.BOTTOM)}。
     *
     * <p>原文用于"水源上方是否被挡住"。1.12.2 用 {@code isSideSolid(pos, DOWN)}
     * 表达同一件事：该方块的底面是实心的。空气返回 false，所以露天水面仍可饮用。
     */
    public static boolean isBottomFaceSolid(World world, int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!world.isBlockLoaded(pos)) {
            return false;
        }
        return world.isSideSolid(pos, EnumFacing.DOWN);
    }

    /** R196 {@code World.getDistanceSqFromDeltas}。 */
    public static double distanceSq(double dx, double dy, double dz) {
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * R196 {@code World.getNearestBlockCandidates}：以 (x, z) 为心做方形螺旋外扩，
     * 每一列再沿 y 由 {@code y - vertical_radius} 扫到 {@code y + vertical_radius}，
     * 命中 {@code block_ids} 之一就登记，收满 {@code max_candidates} 立即返回。
     *
     * <p>顺序必须照抄：AI 拿到的候选表按"由近及远"排，它会按这个顺序取第一条能走通的路，
     * 换顺序等于换行为。
     *
     * @return 实际登记数量
     */
    public static int nearestBlockCandidates(World world, double originX, double originY, double originZ,
                                             int horizontalRadius, int verticalRadius, int maxCandidates,
                                             BlockIdMatcher matcher, int[] outX, int[] outY, int[] outZ,
                                             double[] outDistanceSq) {
        int x = MathHelper.floor(originX);
        int y = MathHelper.floor(originY);
        int z = MathHelper.floor(originZ);
        double ox = originX - 0.5D;
        double oy = originY - 0.5D;
        double oz = originZ - 0.5D;

        int width = horizontalRadius * 2 + 1;
        int minY = y - verticalRadius;
        int maxY = y + verticalRadius;
        int count = 0;
        int run = 1;

        // 中心列
        for (int yy = minY; yy <= maxY; ++yy) {
            if (!matcher.matches(world, x, yy, z)) {
                continue;
            }
            outX[count] = x;
            outY[count] = yy;
            outZ[count] = z;
            outDistanceSq[count] = distanceSq(x - ox, yy - oy, z - oz);
            if (++count == maxCandidates) {
                return maxCandidates;
            }
        }

        while (true) {
            if (run >= width) {
                for (int i = 1; i < run; ++i) {
                    ++x;
                    count = scanColumn(world, matcher, x, z, minY, maxY, ox, oy, oz,
                            count, maxCandidates, outX, outY, outZ, outDistanceSq);
                    if (count >= maxCandidates) {
                        return maxCandidates;
                    }
                }
                return count;
            }
            for (int i = 1; i <= run; ++i) {
                ++x;
                count = scanColumn(world, matcher, x, z, minY, maxY, ox, oy, oz,
                        count, maxCandidates, outX, outY, outZ, outDistanceSq);
                if (count >= maxCandidates) {
                    return maxCandidates;
                }
            }
            for (int i = 1; i <= run; ++i) {
                ++z;
                count = scanColumn(world, matcher, x, z, minY, maxY, ox, oy, oz,
                        count, maxCandidates, outX, outY, outZ, outDistanceSq);
                if (count >= maxCandidates) {
                    return maxCandidates;
                }
            }
            ++run;
            for (int i = 1; i <= run; ++i) {
                --x;
                count = scanColumn(world, matcher, x, z, minY, maxY, ox, oy, oz,
                        count, maxCandidates, outX, outY, outZ, outDistanceSq);
                if (count >= maxCandidates) {
                    return maxCandidates;
                }
            }
            for (int i = 1; i <= run; ++i) {
                --z;
                count = scanColumn(world, matcher, x, z, minY, maxY, ox, oy, oz,
                        count, maxCandidates, outX, outY, outZ, outDistanceSq);
                if (count >= maxCandidates) {
                    return maxCandidates;
                }
            }
            ++run;
        }
    }

    private static int scanColumn(World world, BlockIdMatcher matcher, int x, int z, int minY, int maxY,
                                  double ox, double oy, double oz, int count, int maxCandidates,
                                  int[] outX, int[] outY, int[] outZ, double[] outDistanceSq) {
        for (int yy = minY; yy <= maxY; ++yy) {
            if (!matcher.matches(world, x, yy, z)) {
                continue;
            }
            outX[count] = x;
            outY[count] = yy;
            outZ[count] = z;
            outDistanceSq[count] = distanceSq(x - ox, yy - oy, z - oz);
            if (++count == maxCandidates) {
                return maxCandidates;
            }
        }
        return count;
    }

    /** R196 那份实现直接比对 block id 数组；1.12.2 用方块状态判定，抽成函数接口。 */
    public interface BlockIdMatcher {
        boolean matches(World world, int x, int y, int z);
    }
}
