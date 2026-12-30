package name.icpm.feature.livestock.ai;

import net.minecraft.entity.EntityLiving;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.MathHelper;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAISeekShelterFromRain}：下雨了就找地方躲。
 *
 * <p>判决源 {@code EntityAISeekShelterFromRain.java:17-79}。
 *
 * <p>选点与 {@link ICPMAIGetOutOfWater} 同构，只是把"脚下不是水"换成"这个点不淋雨"。
 * 注意"渴着"的动物不会避雨 —— 它正需要雨水解渴（{@code updateWellness} 里淋雨能加一半的喝水量）。
 */
public class ICPMAISeekShelterFromRain extends ICPMAIMovementTask {

    private static final int MAX_PATH_LENGTH = 16;

    public ICPMAISeekShelterFromRain(EntityLiving owner, float movementSpeed, boolean swimIfNecessary) {
        super(owner, movementSpeed, swimIfNecessary);
    }

    @Override
    public boolean shouldExecute() {
        if (!chanceIn16()) {
            return false;
        }
        if (owner instanceof net.minecraft.entity.passive.EntityAnimal
                && ICPMLivestock.isLivestock(owner)
                && ICPMLivestock.isThirsty((net.minecraft.entity.passive.EntityAnimal) owner)) {
            return false;
        }
        return ICPMWorldScan.isInRain(world, MathHelper.floor(owner.posX),
                MathHelper.floor(owner.posY + (double) owner.height), MathHelper.floor(owner.posZ));
    }

    @Override
    protected Path getMovementPath() {
        int ownerX = MathHelper.floor(owner.posX);
        int ownerY = MathHelper.floor(owner.posY);
        int ownerZ = MathHelper.floor(owner.posZ);
        double shortestDistanceSq = 0.0D;
        Path selected = null;
        int domainSize = MAX_PATH_LENGTH * 2 + 1;

        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = nextInt(domainSize) - MAX_PATH_LENGTH;
            int dy = nextSevenMinusThree();
            int dz = nextInt(domainSize) - MAX_PATH_LENGTH;
            int trialX = ownerX + dx;
            int trialY = ownerY + dy;
            int trialZ = ownerZ + dz;

            for (int i = 0; i < 8 && ICPMWorldScan.isAirOrPassable(world, trialX, trialY - 1, trialZ, false); i++) {
                trialY--;
            }
            for (int i = 0; i < 8 && !ICPMWorldScan.isAirOrPassable(world, trialX, trialY, trialZ, false); i++) {
                trialY++;
            }
            if (!ICPMWorldScan.isAirOrPassable(world, trialX, trialY, trialZ, false)
                    || ICPMWorldScan.isInRain(world, trialX, trialY, trialZ)
                    || ICPMWorldScan.occupiedByLivingEntity(world, trialX, trialY, trialZ)) {
                continue;
            }
            double distanceSq = ICPMWorldScan.distanceSq(dx, dy, dz);
            if (selected != null && !(distanceSq < shortestDistanceSq)) {
                continue;
            }
            Path path = owner.getNavigator().getPathToXYZ((double) trialX, (double) trialY, (double) trialZ);
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            if (ICPMWorldScan.isInRain(world, end.x, end.y, end.z)
                    || ICPMWorldScan.occupiedByLivingEntity(world, end.x, end.y, end.z)) {
                continue;
            }
            distanceSq = ICPMWorldScan.distanceSq(end.x - ownerX, end.y - ownerY, end.z - ownerZ);
            if (selected != null && !(distanceSq < shortestDistanceSq)) {
                continue;
            }
            shortestDistanceSq = distanceSq;
            selected = path;
        }
        return selected;
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (owner instanceof net.minecraft.entity.passive.EntityAnimal
                && ICPMLivestock.isLivestock(owner)
                && ICPMLivestock.isThirsty((net.minecraft.entity.passive.EntityAnimal) owner)) {
            return false;
        }
        return super.shouldContinueExecuting();
    }
}
