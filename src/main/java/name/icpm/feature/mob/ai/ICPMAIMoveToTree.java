package name.icpm.feature.mob.ai;

import net.minecraft.block.Block;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import name.icpm.feature.combat.ICPMFireSpreadCountdown;
import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAIMoveToTree}（{@code EntityAIMoveToTree.java:14-68}）+
 * 其基类 {@code EntityAIMovementTask}（{@code EntityAIMovementTask.java:12-101}）。
 *
 * <p>挂载点：{@code EntityZombie.java:80} {@code this.tasks.addTask(3, new EntityAIMoveToTree(this, 1.0f))}，
 * 本端在 {@code EntityJoinWorldEvent} 里给所有僵尸补上（优先级同为 3）。
 *
 * <p>整条链的意义：燃烧的僵尸每 40 tick 掷一次骰，找 16 格内「靠近玩家的树」并走过去，
 * 找到就把 {@code increased_chance_of_spreading_fire_countdown} 设成 100
 * —— 这是 R196 里该计时器<b>唯一</b>的赋值处，也是燃烧生物把周围点着的概率
 * 从 0.00125 抬到 0.01 的唯一入口（{@code Entity.java:518}）。
 *
 * <p><b>平台差异（记录口径，不是取舍）</b>：
 * <ul>
 *   <li>{@code getNavigator().getPathToXYZ(x,y,z,max_distance)} 4 参在 1.12.2 只有 3 参，
 *       搜索半径由 {@code getPathSearchRange()} 决定（同牧场 AI 的既有口径）；</li>
 *   <li>{@code EntityAIMovementTask} 的 {@code normally_avoids_water} 对应
 *       {@code PathNavigateGround.getCanSwim()} 的<b>反义</b>；本任务 {@code swim_if_necessary=false}，
 *       基类里「路径无效时临时开放游泳再重算」的分支恒不触发，故不改写寻路器；</li>
 *   <li>{@code player.isGhost()} / {@code isZevimrgvInTournament()} 是 MITE 自有状态
 *       （{@code Entity.java:2617}，基类恒 false），1.12.2 无对应表达手段，按「恒 false」处理；</li>
 *   <li>{@code getFootBlockPosY()} = {@code floor(getFootPosY()+1e-4)}
 *       （{@code EntityLivingBase.java:2091-2093}），本端写为 {@code floor(posY+1e-4)}。</li>
 * </ul>
 */
public class ICPMAIMoveToTree extends EntityAIBase {

    private static final int MAX_DISTANCE = 16;
    private static final int MAX_CANDIDATES = 8;

    /** R196 {@code Block.wood.blockID}：1.6.4 的原木在 1.12.2 拆成 LOG / LOG2 两个方块。 */
    private static final ICPMWorldScan.BlockIdMatcher LOG_MATCHER =
            (world, x, y, z) -> {
                Block block = world.getBlockState(new BlockPos(x, y, z)).getBlock();
                return block == Blocks.LOG || block == Blocks.LOG2;
            };

    private final EntityLiving owner;
    private final float movementSpeed;

    // EntityAIMovementTask 的卡住检测（updateTask 维护；本任务 continueExecuting 不读它，照抄不删）
    private int lastOwnerX;
    private int lastOwnerZ;
    private int notMovedCounter;
    private int notMovedThreshold;

    public ICPMAIMoveToTree(EntityLiving taskOwner, float movementSpeed) {
        this.owner = taskOwner;
        this.movementSpeed = movementSpeed;
        this.setMutexBits(1);   // EntityAIMovementTask.java:24
    }

    /** {@code EntityAIMoveToTree.java:23-28}。 */
    @Override
    public boolean shouldExecute() {
        if (this.owner.world.rand.nextInt(40) > 0) {
            return false;
        }
        return this.owner.isBurning();
    }

    /** {@code EntityAIMovementTask.java:48-71}（swim_if_necessary=false 的重算分支不触发）。 */
    @Override
    public void startExecuting() {
        this.lastOwnerX = MathHelper.floor(this.owner.posX);
        this.lastOwnerZ = MathHelper.floor(this.owner.posZ);
        this.notMovedCounter = 0;
        this.notMovedThreshold = 30 + this.owner.world.rand.nextInt(20);
        // R196 这里保存 normally_avoids_water（= getAvoidsWater()；1.12.2 的 getCanSwim() 是反义）
        // 供 swim_if_necessary 分支与 resetTask 恢复使用。本任务 swim_if_necessary=false，
        // 从不改写寻路器，故无需保存/恢复；见类注释「平台差异」。
        // path_is_valid 只在该分支使用，计算无副作用，照抄语义即 setPath
        this.owner.getNavigator().setPath(this.getMovementPath(), this.movementSpeed);
    }

    /** {@code EntityAIMovementTask.java:73-76}。 */
    @Override
    public void updateTask() {
        this.owner.getNavigator().setSpeed(this.movementSpeed);
        int x = MathHelper.floor(this.owner.posX);
        int z = MathHelper.floor(this.owner.posZ);
        if (x == this.lastOwnerX && z == this.lastOwnerZ) {
            ++this.notMovedCounter;
        } else {
            this.lastOwnerX = x;
            this.lastOwnerZ = z;
            this.notMovedCounter = 0;
        }
    }

    /** {@code EntityAIMoveToTree.java:64-67}：刻意不用基类的 taskOwnerIsStuck()。 */
    @Override
    public boolean shouldContinueExecuting() {
        return !this.owner.getNavigator().noPath();
    }

    /** {@code EntityAIMoveToTree.java:69-72}（寻路器未被本任务改写，无需恢复避水）。 */
    @Override
    public void resetTask() {
        this.owner.getNavigator().clearPath();
    }

    /** {@code EntityAIMoveToTree.java:30-62 getMovementPath}。 */
    private Path getMovementPath() {
        int[] candidateX = new int[MAX_CANDIDATES];
        int[] candidateY = new int[MAX_CANDIDATES];
        int[] candidateZ = new int[MAX_CANDIDATES];
        double[] distanceSq = new double[MAX_CANDIDATES];
        int candidates = ICPMWorldScan.nearestBlockCandidates(this.owner.world,
                this.owner.posX, this.owner.posY + (double) (this.owner.height * 0.75F),
                this.owner.posZ, MAX_DISTANCE, MAX_DISTANCE / 4, MAX_CANDIDATES,
                LOG_MATCHER, candidateX, candidateY, candidateZ, distanceSq);
        if (candidates == 0) {
            return null;
        }
        for (int i = 0; i < candidates; ++i) {
            int x = candidateX[i];
            int y = candidateY[i];
            int z = candidateZ[i];
            for (EntityPlayer player : this.owner.world.playerEntities) {
                if (player.isDead || player.getHealth() <= 0.0F) {
                    continue;
                }
                int footY = MathHelper.floor(player.posY + 1.0E-4D);
                if (footY <= y + 2 || footY >= y + 9) {
                    continue;
                }
                int dx = MathHelper.floor(player.posX) - x;
                int dz = MathHelper.floor(player.posZ) - z;
                if (dx * dx + dz * dz > 32) {
                    continue;
                }
                Path path = this.owner.getNavigator().getPathToXYZ(
                        candidateX[i], candidateY[i], candidateZ[i]);
                if (path == null) {
                    continue;
                }
                PathPoint finalPoint = path.getFinalPathPoint();
                if (finalPoint == null || !(ICPMWorldScan.distanceSq(
                        finalPoint.x - x, finalPoint.y - y, finalPoint.z - z) < 2.0D)) {
                    continue;
                }
                // EntityAIMoveToTree.java:55 —— 全 R196 源码里唯一的赋值处
                ICPMFireSpreadCountdown.set(this.owner, 100);
                return path;
            }
        }
        return null;
    }
}
