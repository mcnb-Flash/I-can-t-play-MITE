package name.icpm.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;

/**
 * R196 {@code EntityAIAvoidFire}（EntityAIAvoidFire.java:15-86）—— 动物与雪傀儡主动避火。
 *
 * <p>R196 算法：每 tick 1/10 概率检查 8 格水平 / 2 格垂直内是否有火；发现后收集最多 16 处
 * 最近火源，做 16 次随机试位（水平 ±8、垂直 −3..+4，向下最多 8 格找落脚、向上最多 8 格找
 * 空位），选出「到最近火源距离平方」最大且寻路终点仍更远的路径并沿其逃离。
 *
 * <p>1.21.11 无此 AI（原版动物只会在着火后乱跑），以 {@code PathNavigation.createPath/moveTo}
 * 复现 R196 选点逻辑。
 */
public class AvoidFireGoal extends Goal {

    private static final int MAX_PATH_LENGTH = 8;
    private static final int MAX_FIRES = 16;
    private static final int TRIALS = 16;

    private final PathfinderMob mob;
    private final double speed;
    private Path selectedPath;

    public AvoidFireGoal(PathfinderMob mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    /** R196 shouldExecute()：1/10 概率 + 8 格水平 / 2 格垂直内有火。 */
    @Override
    public boolean canUse() {
        if (this.mob.getRandom().nextInt(10) > 0) {
            return false;
        }
        Level level = this.mob.level();
        BlockPos origin = this.mob.blockPosition();
        for (int dx = -MAX_PATH_LENGTH; dx <= MAX_PATH_LENGTH; dx++) {
            for (int dz = -MAX_PATH_LENGTH; dz <= MAX_PATH_LENGTH; dz++) {
                for (int dy = -2; dy <= 2; dy++) {
                    if (level.getBlockState(origin.offset(dx, dy, dz)).is(Blocks.FIRE)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 路径走完即结束本次避火（对应 R196 EntityAIMovementTask 持续条件）。 */
    @Override
    public boolean canContinueToUse() {
        return this.selectedPath != null && !this.mob.getNavigation().isDone();
    }

    @Override
    public void start() {
        Level level = this.mob.level();
        BlockPos origin = this.mob.blockPosition();
        List<BlockPos> fires = collectFires(level, origin);
        if (fires.isEmpty()) {
            this.selectedPath = null;
            return;
        }

        int x0 = origin.getX();
        int y0 = origin.getY();
        int z0 = origin.getZ();
        double bestDistance = nearestFireDistSq(fires, x0, y0, z0);
        Path bestPath = null;

        for (int attempt = 0; attempt < TRIALS; attempt++) {
            int tx = x0 + this.mob.getRandom().nextInt(MAX_PATH_LENGTH * 2 + 1) - MAX_PATH_LENGTH;
            int ty = y0 + this.mob.getRandom().nextInt(8) - 3;
            int tz = z0 + this.mob.getRandom().nextInt(MAX_PATH_LENGTH * 2 + 1) - MAX_PATH_LENGTH;

            int i;
            for (i = 0; i < 8 && isPassable(level, tx, ty - 1, tz); i++) {
                ty--;
            }
            for (i = 0; i < 8 && !isPassable(level, tx, ty, tz); i++) {
                ty++;
            }
            if (i >= 8) {
                continue;
            }

            double distSq = nearestFireDistSq(fires, tx, ty, tz);
            if (distSq <= bestDistance) {
                continue;
            }
            Path path = this.mob.getNavigation().createPath(tx, ty, tz, MAX_PATH_LENGTH);
            if (path == null || path.getEndNode() == null) {
                continue;
            }
            var end = path.getEndNode();
            double endDistSq = nearestFireDistSq(fires, end.x, end.y, end.z);
            if (endDistSq > bestDistance) {
                bestDistance = endDistSq;
                bestPath = path;
            }
        }

        this.selectedPath = bestPath;
        if (bestPath != null) {
            this.mob.getNavigation().moveTo(bestPath, this.speed);
        }
    }

    @Override
    public void stop() {
        this.selectedPath = null;
    }

    /** R196 World.getNearestBlockCandidates(..., max_path_length*2, max_path_length/2, 16, fire)。 */
    private static List<BlockPos> collectFires(Level level, BlockPos origin) {
        List<BlockPos> fires = new ArrayList<>();
        int r = MAX_PATH_LENGTH * 2;
        int v = MAX_PATH_LENGTH / 2;
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                for (int dy = -v; dy <= v; dy++) {
                    BlockPos p = origin.offset(dx, dy, dz);
                    if (level.getBlockState(p).is(Blocks.FIRE)) {
                        fires.add(p);
                    }
                }
            }
        }
        fires.sort(Comparator.comparingDouble(p -> distSq(origin.getX(), origin.getY(), origin.getZ(), p)));
        if (fires.size() > MAX_FIRES) {
            return new ArrayList<>(fires.subList(0, MAX_FIRES));
        }
        return fires;
    }

    private static double nearestFireDistSq(List<BlockPos> fires, int x, int y, int z) {
        double best = Double.MAX_VALUE;
        for (BlockPos fire : fires) {
            double d = distSq(x, y, z, fire);
            if (d < best) {
                best = d;
            }
        }
        return best;
    }

    private static double distSq(int x, int y, int z, BlockPos p) {
        double dx = x - p.getX();
        double dy = y - p.getY();
        double dz = z - p.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    /** R196 World.isAirOrPassableBlock(..., false)：无运动阻挡。 */
    private static boolean isPassable(Level level, int x, int y, int z) {
        BlockPos p = new BlockPos(x, y, z);
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }
}
