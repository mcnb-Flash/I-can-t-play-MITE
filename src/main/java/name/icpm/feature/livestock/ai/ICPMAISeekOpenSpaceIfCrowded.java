package name.icpm.feature.livestock.ai;

import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAISeekOpenSpaceIfCrowded}：住得太挤就自己走开。
 *
 * <p>判决源 {@code EntityAISeekOpenSpaceIfCrowded.java:15-111}。
 *
 * <p>与其它五个不同，这个不继承 {@code EntityAIMovementTask}，自己管寻路。
 * "拥挤"的定义是"不露天"或"5×2×5 范围内活体超过 2 只"。
 *
 * <p>优先级 3，比找食找水低，比避雨高 —— 因为拥挤每天都在扣自由度，
 * 掉到 0.25 以下动物就不算"状态良好"，也就不产出了。
 */
public class ICPMAISeekOpenSpaceIfCrowded extends EntityAIBase {

    private final EntityAnimal livestock;
    private final float movementSpeed;
    private int randomNumberIndex;

    public ICPMAISeekOpenSpaceIfCrowded(EntityAnimal livestock, float movementSpeed) {
        this.livestock = livestock;
        this.movementSpeed = movementSpeed;
        this.setMutexBits(3);
        this.randomNumberIndex = livestock.getRNG().nextInt();
    }

    @Override
    public boolean shouldExecute() {
        if (ICPMLivestock.getFreedom(livestock) > 0.5F) {
            return false;
        }
        if (!ICPMLivestock.isCrowded(livestock)) {
            return true;
        }
        int bound = ICPMLivestock.getFreedom(livestock) < 0.25F ? 10 : 40;
        return livestock.getRNG().nextInt(bound) == 0;
    }

    /**
     * R196 {@code getShortestPathToFreedom}：一半的尝试在 ±8 的小圈里找，
     * 一半在 ±16 的大圈里找；越挤找得越多（16 次、取前 2 条），不挤就随便试 4 次。
     */
    private Path getShortestPathToFreedom() {
        boolean veryCrowded = ICPMLivestock.getFreedom(livestock) < 0.25F;
        int entityX = MathHelper.floor(livestock.posX);
        int entityY = MathHelper.floor(livestock.posY);
        int entityZ = MathHelper.floor(livestock.posZ);
        Path shortest = null;
        int shortestLength = -1;
        int pathsFound = 0;
        int maxPaths = veryCrowded ? 2 : 1;
        int attempts = veryCrowded ? 16 : 4;

        for (int attempt = 0; attempt < attempts; attempt++) {
            int dx;
            int dz;
            int dy = livestock.getRNG().nextInt(7) - 3;
            if (attempt % 2 == 0) {
                dx = livestock.getRNG().nextInt(17) - 8;
                dz = livestock.getRNG().nextInt(17) - 8;
            } else {
                dx = livestock.getRNG().nextInt(33) - 16;
                dz = livestock.getRNG().nextInt(33) - 16;
            }
            int x = entityX + dx;
            int y = entityY + dy;
            int z = entityZ + dz;

            // 脚下是空气或高草就往下探
            for (int i = 0; i < 8 && isAirOrTallGrass(x, y - 1, z); i++) {
                y--;
            }
            // 卡在石头/泥土/草里就往上抬
            for (int i = 0; i < 8 && isStoneDirtOrGrass(x, y, z); i++) {
                y++;
            }

            if (isWaterAt(x, y - 1, z)) {
                continue;
            }
            if (ICPMLivestock.isCrowded(livestock, x, y, z)) {
                continue;
            }
            Path path = livestock.getNavigator().getPathToXYZ((double) x, (double) y, (double) z);
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            if (ICPMLivestock.isCrowded(livestock, end.x, end.y, end.z)) {
                continue;
            }
            int length = path.getCurrentPathLength();
            if (shortest != null && length >= shortestLength) {
                continue;
            }
            shortest = path;
            shortestLength = length;
            if (++pathsFound > maxPaths) {
                break;
            }
        }
        return shortest;
    }

    private boolean isAirOrTallGrass(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!livestock.world.isBlockLoaded(pos)) {
            return false;
        }
        net.minecraft.block.Block block = livestock.world.getBlockState(pos).getBlock();
        return block == net.minecraft.init.Blocks.AIR || block == net.minecraft.init.Blocks.TALLGRASS;
    }

    private boolean isStoneDirtOrGrass(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!livestock.world.isBlockLoaded(pos)) {
            return false;
        }
        net.minecraft.block.Block block = livestock.world.getBlockState(pos).getBlock();
        return block == net.minecraft.init.Blocks.STONE
                || block == net.minecraft.init.Blocks.DIRT
                || block == net.minecraft.init.Blocks.GRASS;
    }

    private boolean isWaterAt(int x, int y, int z) {
        BlockPos pos = new BlockPos(x, y, z);
        if (!livestock.world.isBlockLoaded(pos)) {
            return false;
        }
        net.minecraft.block.Block block = livestock.world.getBlockState(pos).getBlock();
        return block == net.minecraft.init.Blocks.WATER
                || block == net.minecraft.init.Blocks.FLOWING_WATER;
    }

    @Override
    public void startExecuting() {
        if (!ICPMLivestock.isCrowded(livestock)) {
            return;
        }
        livestock.getNavigator().setPath(getShortestPathToFreedom(), (double) movementSpeed);
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (ICPMLivestock.getFreedom(livestock) > 0.95F) {
            return false;
        }
        if (!ICPMLivestock.isCrowded(livestock)) {
            resetTask();
            return true;
        }
        return !livestock.getNavigator().noPath();
    }

    @Override
    public void resetTask() {
        livestock.getNavigator().clearPath();
    }
}
