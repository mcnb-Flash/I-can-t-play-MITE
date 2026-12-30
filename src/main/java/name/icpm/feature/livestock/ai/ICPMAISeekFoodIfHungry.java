package name.icpm.feature.livestock.ai;

import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.MathHelper;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAISeekFoodIfHungry}：饿了就去找草皮或高草。
 *
 * <p>判决源 {@code EntityAISeekFoodIfHungry.java:15-71}。
 *
 * <p>关键在"多久想起来一次"：饿得越狠，掷骰子的门槛越低 ——
 * 快饿死时 1/10、很饿时 1/40、只是有点饿 1/120（每次 AI 检查都掷一次）。
 * 但脚下已经有草的话立刻开工，不用等骰子。
 */
public class ICPMAISeekFoodIfHungry extends ICPMAIMovementTask {

    private final EntityAnimal livestock;

    public ICPMAISeekFoodIfHungry(EntityAnimal owner, float movementSpeed, boolean swimIfNecessary) {
        super(owner, movementSpeed, swimIfNecessary);
        this.livestock = owner;
    }

    @Override
    public boolean shouldExecute() {
        if (!ICPMLivestock.isHungry(livestock)) {
            return false;
        }
        if (ICPMLivestock.isNearFood(livestock, 0.0F)) {
            return true;
        }
        int bound = ICPMLivestock.isDesperateForFood(livestock) ? 10
                : (ICPMLivestock.isVeryHungry(livestock) ? 40 : 120);
        return owner.getRNG().nextInt(bound) <= 0;
    }

    @Override
    protected Path getMovementPath() {
        boolean veryHungry = ICPMLivestock.isVeryHungry(livestock);
        boolean desperate = ICPMLivestock.isDesperateForFood(livestock);
        int maxCandidates = desperate ? 24 : (veryHungry ? 16 : 8);
        int maxDistance = desperate ? 48 : (veryHungry ? 32 : 16);

        int[] xs = new int[maxCandidates];
        int[] ys = new int[maxCandidates];
        int[] zs = new int[maxCandidates];
        double[] distances = new double[maxCandidates];
        int found = ICPMWorldScan.nearestBlockCandidates(world,
                livestock.posX, livestock.posY + (double) livestock.height * 0.75D, livestock.posZ,
                maxDistance, maxDistance / 8, maxCandidates,
                (w, bx, by, bz) -> ICPMLivestock.isFoodSource(w, new net.minecraft.util.math.BlockPos(bx, by, bz)),
                xs, ys, zs, distances);

        for (int i = 0; i < found; i++) {
            Path path = owner.getNavigator().getPathToXYZ((double) xs[i], (double) ys[i], (double) zs[i]);
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            if (!ICPMLivestock.isNearFood(livestock, end.x, end.y, end.z, 0.0F)) {
                continue;
            }
            return path;
        }
        return findPathAwayFromXYZ(MathHelper.floor(livestock.posX), MathHelper.floor(livestock.posY),
                MathHelper.floor(livestock.posZ), 16, 32);
    }

    @Override
    public void startExecuting() {
        if (ICPMLivestock.isNearFood(livestock, 0.0F)) {
            return;
        }
        super.startExecuting();
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (ICPMLivestock.getFood(livestock) > 0.95F) {
            return false;
        }
        if (ICPMLivestock.isNearFood(livestock, 0.0F)) {
            resetTask();
            return true;
        }
        return super.shouldContinueExecuting();
    }
}
