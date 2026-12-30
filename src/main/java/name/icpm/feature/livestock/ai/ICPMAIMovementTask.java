package name.icpm.feature.livestock.ai;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAIMovementTask}：所有"往某处走"的 AI 的公共骨架。
 *
 * <p>判决源：{@code EntityAIMovementTask.java:12-101}。
 *
 * <p>它比 1.12.2 自带的移动类 AI 多做三件事：
 * <ol>
 *   <li>算出来的路径如果终点离自己不到 1 格，视为无效（防止原地打转）；</li>
 *   <li>路径无效且"本来会避水"时，临时允许下水重算一次；</li>
 *   <li>连续 30~50 tick 位置没变就判定卡住，主动结束任务。</li>
 * </ol>
 *
 * <p><b>平台映射</b>：R196 的 {@code PathNavigate.getAvoidsWater/setAvoidsWater} 在 1.12.2
 * 已不存在，取而代之的是 {@code PathNavigateGround.getCanSwim/setCanSwim}，两者互为反义。
 */
public abstract class ICPMAIMovementTask extends EntityAIBase {

    protected final EntityLiving owner;
    protected final float movementSpeed;
    protected final boolean swimIfNecessary;
    protected final World world;

    protected boolean normallyAvoidsWater;
    protected int randomNumberIndex;

    private int lastOwnerX;
    private int lastOwnerZ;
    private int ownerHasNotMovedCounter;
    private int ownerHasNotMovedThreshold;

    protected ICPMAIMovementTask(EntityLiving owner, float movementSpeed, boolean swimIfNecessary) {
        this.owner = owner;
        this.movementSpeed = movementSpeed;
        this.swimIfNecessary = swimIfNecessary;
        this.world = owner.world;
        this.randomNumberIndex = owner.getRNG().nextInt();
        this.setMutexBits(1);
    }

    protected abstract Path getMovementPath();

    protected float getMovementSpeed() {
        return movementSpeed;
    }

    protected boolean isStuck() {
        return ownerHasNotMovedCounter > ownerHasNotMovedThreshold;
    }

    private void checkIfOwnerHasMoved() {
        int x = MathHelper.floor(owner.posX);
        int z = MathHelper.floor(owner.posZ);
        if (x == lastOwnerX && z == lastOwnerZ) {
            ownerHasNotMovedCounter++;
        } else {
            lastOwnerX = x;
            lastOwnerZ = z;
            ownerHasNotMovedCounter = 0;
        }
    }

    @Override
    public void startExecuting() {
        lastOwnerX = MathHelper.floor(owner.posX);
        lastOwnerZ = MathHelper.floor(owner.posZ);
        ownerHasNotMovedCounter = 0;
        ownerHasNotMovedThreshold = 30 + owner.getRNG().nextInt(20);

        PathNavigate navigator = owner.getNavigator();
        normallyAvoidsWater = avoidsWater(navigator);

        Path path = getMovementPath();
        boolean valid = path != null && !path.isFinished();
        if (valid) {
            PathPoint end = path.getFinalPathPoint();
            double distanceSq = ICPMWorldScan.distanceSq(
                    owner.posX - (double) end.x, owner.posY - (double) end.y, owner.posZ - (double) end.z);
            if (distanceSq < 1.0D) {
                valid = false;
            }
        }
        if (!valid && normallyAvoidsWater && swimIfNecessary) {
            setAvoidsWater(navigator, false);
            path = getMovementPath();
        }
        navigator.setPath(path, (double) getMovementSpeed());
    }

    @Override
    public void updateTask() {
        owner.getNavigator().setSpeed((double) getMovementSpeed());
        checkIfOwnerHasMoved();
    }

    @Override
    public boolean shouldContinueExecuting() {
        return !isStuck() && !owner.getNavigator().noPath();
    }

    @Override
    public void resetTask() {
        PathNavigate navigator = owner.getNavigator();
        navigator.clearPath();
        setAvoidsWater(navigator, normallyAvoidsWater);
    }

    private static boolean avoidsWater(PathNavigate navigator) {
        if (navigator instanceof PathNavigateGround) {
            return !((PathNavigateGround) navigator).getCanSwim();
        }
        return true;
    }

    private static void setAvoidsWater(PathNavigate navigator, boolean avoidsWater) {
        if (navigator instanceof PathNavigateGround) {
            ((PathNavigateGround) navigator).setCanSwim(!avoidsWater);
        }
    }

    /** R196 的 {@code RNG.int_max[i] % n} —— 均匀取 {@code 0..n-1}。 */
    protected int nextInt(int bound) {
        return owner.getRNG().nextInt(bound);
    }

    /** R196 的 {@code RNG.int_7_minus_3} —— 均匀取 {@code -3..3}。 */
    protected int nextSevenMinusThree() {
        return owner.getRNG().nextInt(7) - 3;
    }

    /** R196 的 {@code RNG.int_17_minus_8} —— 均匀取 {@code -8..8}。 */
    protected int nextSeventeenMinusEight() {
        return owner.getRNG().nextInt(17) - 8;
    }

    /** R196 的 {@code RNG.chance_in_16}。 */
    protected boolean chanceIn16() {
        return owner.getRNG().nextInt(16) == 0;
    }

    /**
     * R196 {@code World.findEntityPathTowardXYZ}：在半径内随机撒 16 个落点，取"比当前更靠近目标"
     * 且路径终点也更靠近的那条路。
     *
     * <p>判决源 {@code World.java:3992-4022}。1.12.2 没有这个工具方法，这里按原文逐步搬运。
     */
    protected Path findPathTowardXYZ(int targetX, int targetY, int targetZ, int maxPathLength) {
        int originX = MathHelper.floor(owner.posX);
        int originY = MathHelper.floor(owner.posY);
        int originZ = MathHelper.floor(owner.posZ);
        double bestDistanceSq = ICPMWorldScan.distanceSq(originX - targetX, originY - targetY, originZ - targetZ);
        Path selected = null;
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = nextInt(maxPathLength * 2 + 1) - maxPathLength;
            int dy = nextSevenMinusThree();
            int dz = nextInt(maxPathLength * 2 + 1) - maxPathLength;
            int trialX = originX + dx;
            int trialY = originY + dy;
            int trialZ = originZ + dz;
            for (int i = 0; i < 8 && ICPMWorldScan.isAirOrPassable(world, trialX, trialY - 1, trialZ, false); i++) {
                trialY--;
            }
            for (int i = 0; i < 8 && !ICPMWorldScan.isAirOrPassable(world, trialX, trialY, trialZ, false); i++) {
                trialY++;
            }
            double distanceSq = ICPMWorldScan.distanceSq(
                    trialX - targetX, trialY - targetY, trialZ - targetZ);
            if (!(distanceSq < bestDistanceSq)) {
                continue;
            }
            Path path = owner.getNavigator().getPathToXYZ((double) trialX, (double) trialY, (double) trialZ);
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            distanceSq = ICPMWorldScan.distanceSq(
                    end.x - targetX, end.y - targetY, end.z - targetZ);
            if (!(distanceSq < bestDistanceSq)) {
                continue;
            }
            bestDistanceSq = distanceSq;
            selected = path;
        }
        return selected;
    }

    /**
     * R196 {@code World.findEntityPathAwayFromXYZ}：同上，但要求落点"至少离目标 minDistance 远、
     * 且比当前更远"。判决源 {@code World.java:4025-4056}。
     */
    protected Path findPathAwayFromXYZ(int targetX, int targetY, int targetZ, int minDistance, int maxPathLength) {
        int originX = MathHelper.floor(owner.posX);
        int originY = MathHelper.floor(owner.posY);
        int originZ = MathHelper.floor(owner.posZ);
        int minDistanceSq = minDistance * minDistance;
        double furthestDistanceSq = ICPMWorldScan.distanceSq(
                originX - targetX, originY - targetY, originZ - targetZ);
        Path selected = null;
        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = nextInt(maxPathLength * 2 + 1) - maxPathLength;
            int dy = nextSevenMinusThree();
            int dz = nextInt(maxPathLength * 2 + 1) - maxPathLength;
            int trialX = originX + dx;
            int trialY = originY + dy;
            int trialZ = originZ + dz;
            for (int i = 0; i < 8 && ICPMWorldScan.isAirOrPassable(world, trialX, trialY - 1, trialZ, false); i++) {
                trialY--;
            }
            for (int i = 0; i < 8 && !ICPMWorldScan.isAirOrPassable(world, trialX, trialY, trialZ, false); i++) {
                trialY++;
            }
            double distanceSq = ICPMWorldScan.distanceSq(
                    trialX - targetX, trialY - targetY, trialZ - targetZ);
            if (!(distanceSq >= (double) minDistanceSq) || !(distanceSq > furthestDistanceSq)) {
                continue;
            }
            Path path = owner.getNavigator().getPathToXYZ((double) trialX, (double) trialY, (double) trialZ);
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            distanceSq = ICPMWorldScan.distanceSq(
                    end.x - targetX, end.y - targetY, end.z - targetZ);
            if (!(distanceSq >= (double) minDistanceSq) || !(distanceSq > furthestDistanceSq)) {
                continue;
            }
            furthestDistanceSq = distanceSq;
            selected = path;
        }
        return selected;
    }
}
