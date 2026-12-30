package name.icpm.feature.livestock.ai;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAIGetOutOfWater}：掉水里就爬上岸。
 *
 * <p>判决源 {@code EntityAIGetOutOfWater.java:17-89}。
 *
 * <p>触发的骰子是 1/16，而且"正渴着"的动物不会上岸（它正要往水边凑）。
 * 选点逻辑值得注意：撒 16 个点，每个点先向下探 8 格、再向上探 8 格找落脚处，
 * 要求"点本身能站、脚下不是水、也没被别的生物占着"，然后取离自己最近的那个。
 */
public class ICPMAIGetOutOfWater extends ICPMAIMovementTask {

    private static final int MAX_PATH_LENGTH = 16;

    public ICPMAIGetOutOfWater(EntityLiving owner, float movementSpeed) {
        super(owner, movementSpeed, true);
    }

    @Override
    public boolean shouldExecute() {
        if (owner.getRidingEntity() instanceof EntityPlayer) {
            return false;
        }
        if (!chanceIn16()) {
            return false;
        }
        if (owner instanceof net.minecraft.entity.passive.EntityAnimal
                && ICPMLivestock.isLivestock(owner)
                && ICPMLivestock.isThirsty((net.minecraft.entity.passive.EntityAnimal) owner)) {
            return false;
        }
        // R196 还判了 breathesAir / canBreatheUnderwater；1.12.2 的家畜恒为"呼吸空气且不能水下呼吸"，
        // 这两个条件永远成立，因此省略。
        return owner.isInWater();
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
                    || ICPMWorldScan.isAirOrPassable(world, trialX, trialY - 1, trialZ, true)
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
            if (ICPMWorldScan.isAirOrPassable(world, end.x, end.y - 1, end.z, true)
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

        if (selected == null && owner instanceof net.minecraft.entity.passive.EntityAnimal) {
            // R196 退回"往出生点走"；1.12.2 的实体没有出生点字段，用 ICPMLivestock 自己记的那个。
            BlockPos spawn = ICPMLivestock.getSpawnPoint((net.minecraft.entity.passive.EntityAnimal) owner);
            selected = findPathTowardXYZ(spawn.getX(), spawn.getY(), spawn.getZ(), 16);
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
