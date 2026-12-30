package name.icpm.feature.livestock.ai;

import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.MathHelper;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAISeekWaterIfThirsty}：渴了就找水源。
 *
 * <p>判决源 {@code EntityAISeekWaterIfThirsty.java:15-71}。结构与
 * {@link ICPMAISeekFoodIfHungry} 对称，区别是水源的落点要再确认一次
 * "终点旁边确实有水" —— 因为寻路可能停在水的上一层或隔一块石头。
 */
public class ICPMAISeekWaterIfThirsty extends ICPMAIMovementTask {

    private final EntityAnimal livestock;

    public ICPMAISeekWaterIfThirsty(EntityAnimal owner, float movementSpeed, boolean swimIfNecessary) {
        super(owner, movementSpeed, swimIfNecessary);
        this.livestock = owner;
    }

    @Override
    public boolean shouldExecute() {
        if (!ICPMLivestock.isThirsty(livestock)) {
            return false;
        }
        if (ICPMLivestock.isNearWaterSource(livestock)) {
            return true;
        }
        int bound = ICPMLivestock.isDesperateForWater(livestock) ? 10
                : (ICPMLivestock.isVeryThirsty(livestock) ? 40 : 120);
        return owner.getRNG().nextInt(bound) <= 0;
    }

    @Override
    protected Path getMovementPath() {
        boolean veryThirsty = ICPMLivestock.isVeryThirsty(livestock);
        boolean desperate = ICPMLivestock.isDesperateForWater(livestock);
        int maxCandidates = desperate ? 24 : (veryThirsty ? 16 : 8);
        int maxDistance = desperate ? 48 : (veryThirsty ? 32 : 16);

        int[] xs = new int[maxCandidates];
        int[] ys = new int[maxCandidates];
        int[] zs = new int[maxCandidates];
        double[] distances = new double[maxCandidates];
        int found = ICPMWorldScan.nearestBlockCandidates(world,
                livestock.posX, livestock.posY + (double) livestock.height * 0.75D, livestock.posZ,
                maxDistance, maxDistance / 8, maxCandidates,
                (w, bx, by, bz) -> ICPMLivestock.isWaterSource(w,
                        new net.minecraft.util.math.BlockPos(bx, by, bz),
                        livestock.posY + (double) livestock.getEyeHeight()),
                xs, ys, zs, distances);

        for (int i = 0; i < found; i++) {
            Path path = owner.getNavigator().getPathToXYZ((double) xs[i], (double) ys[i], (double) zs[i]);
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            if (!ICPMLivestock.isNearWaterSource(livestock, end.x, end.y, end.z)) {
                continue;
            }
            return path;
        }
        return findPathAwayFromXYZ(MathHelper.floor(livestock.posX), MathHelper.floor(livestock.posY),
                MathHelper.floor(livestock.posZ), 16, 32);
    }

    @Override
    public void startExecuting() {
        if (ICPMLivestock.isNearWaterSource(livestock)) {
            resetTask();
            return;
        }
        super.startExecuting();
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (ICPMLivestock.getWater(livestock) > 0.95F) {
            return false;
        }
        if (ICPMLivestock.isNearWaterSource(livestock)) {
            resetTask();
            return true;
        }
        return super.shouldContinueExecuting();
    }
}
