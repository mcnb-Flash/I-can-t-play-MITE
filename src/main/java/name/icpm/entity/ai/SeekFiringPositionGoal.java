package name.icpm.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.EnumSet;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.StreamSupport;

/**
 * R196 EntityAISeekFiringPosition（src_deobf/EntityAISeekFiringPosition.java）忠实移植。
 *
 * <p>R196 判决源：
 * <ul>
 *   <li>{@code shouldExecute}（:26-45）：无攻击目标 + {@code RNG.chance_in_16}（1/16）；
 *       遍历 30 格（900=30²）内玩家：若存在"能看见"的玩家 → 放弃（已有目标可射）；
 *       否则把"看不见"的玩家收入候选（最多 16 个）。有候选才执行。</li>
 *   <li>{@code getMovementPath}（:47-83）：16 格内对每个候选玩家做 4 次随机采样，
 *       找脚下实心、无生物占据、且从该点（+眼高）能看见目标玩家（≤30格）的位置，
 *       寻路过去；终点同样必须能看见目标。</li>
 *   <li>{@code continueExecuting}（:85-95）：一旦获得攻击目标立即停；1/16 概率检查
 *       若任一候选玩家变得可见也停；否则走完路径。</li>
 *   <li>{@code resetTask}（:97-100）：清空候选。</li>
 *   <li>注册点：{@code EntitySkeleton.java:279-286 setCombatTask} —— 仅当持有 ItemBow 时
 *       {@code addTask(3, EntityAISeekFiringPosition)}；无弓（近战骷髅）不注册。</li>
 * </ul>
 *
 * <p>平台适配：1.21.11 无 MITE 的 {@code EntitySenses.canSee} / {@code canEntityBeSeenFrom(x,y,z,dist)}，
 * 用 {@code LivingEntity.hasLineOfSight(player)} 判断"骷髅当前能否射到"；
 * 从候选点用 {@code Level.clip} 射线到玩家眼睛判断"从新位置能否射到"。
 * 触发频率、30格半径、16格寻路、16候选上限、无目标触发均按源码。
 */
public class SeekFiringPositionGoal extends Goal {

    private static final int MAX_DISTANCE = 16;
    private static final double PLAYER_RANGE_SQ = 900.0; // R196 :34 —— 900 = 30²

    private final Mob mob;
    private final double speed;
    private final List<Player> candidates = new ArrayList<>();

    public SeekFiringPositionGoal(Mob mob, double speed) {
        this.mob = mob;
        this.speed = speed;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // R196 :279-286 —— 仅持弓时注册/生效（这里运行时判定，兼容守卫近远切换）
        if (!(this.mob.getMainHandItem().getItem() instanceof BowItem)) {
            return false;
        }
        if (this.mob.getTarget() != null) {
            return false;
        }
        if (this.mob.getRandom().nextInt(16) != 0) {
            return false;
        }
        this.candidates.clear();
        for (Player player : this.mob.level().players()) {
            if (this.mob.distanceToSqr(player) > PLAYER_RANGE_SQ) {
                continue;
            }
            // R196 :36-38 —— 能看见任一玩家就放弃（说明有现成射击目标）
            if (this.mob instanceof LivingEntity living && living.hasLineOfSight(player)) {
                this.candidates.clear();
                return false;
            }
            if (this.candidates.size() < 16) {
                this.candidates.add(player);
            }
        }
        if (this.candidates.isEmpty()) {
            return false;
        }
        return this.findFiringPos() != null;
    }

    @Override
    public void start() {
        BlockPos pos = this.findFiringPos();
        if (pos != null) {
            this.mob.getNavigation().moveTo(pos.getX(), pos.getY(), pos.getZ(), this.speed);
        }
    }

    @Override
    public boolean canContinueToUse() {
        if (this.mob.getTarget() != null) {
            return false;
        }
        // R196 :88-94 —— 1/16 概率检查：任一候选玩家变得可见则停
        if (this.mob.getRandom().nextInt(16) == 0) {
            for (Player player : this.candidates) {
                if (this.mob instanceof LivingEntity living && living.hasLineOfSight(player)) {
                    return false;
                }
            }
        }
        return !this.mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
        this.candidates.clear();
    }

    /** 16 格内找最近的、能看见某候选玩家、且脚下实心的位置。 */
    private BlockPos findFiringPos() {
        Level level = this.mob.level();
        BlockPos origin = this.mob.blockPosition();
        final double eyeHeight = this.mob.getEyeHeight();

        return StreamSupport.stream(
                        BlockPos.spiralAround(origin, MAX_DISTANCE, Direction.EAST, Direction.SOUTH).spliterator(), false)
                .filter(pos -> {
                    FluidState fluid = level.getFluidState(pos);
                    BlockState below = level.getBlockState(pos.below());
                    if (!fluid.isEmpty() || below.isAir()) {
                        return false;
                    }
                    Vec3 from = new Vec3(pos.getX() + 0.5, pos.getY() + eyeHeight, pos.getZ() + 0.5);
                    for (Player player : this.candidates) {
                        if (player.distanceToSqr(from) <= PLAYER_RANGE_SQ && canSeeFrom(level, from, player)) {
                            return true;
                        }
                    }
                    return false;
                })
                .min(Comparator.comparingDouble(pos -> pos.distSqr(origin)))
                .map(pos -> (BlockPos) pos)
                .orElse(null);
    }

    /** 从 from 点到玩家眼睛做方块射线，无遮挡即"能看见"（等价 R196 canEntityBeSeenFrom）。 */
    private static boolean canSeeFrom(Level level, Vec3 from, Player player) {
        Vec3 to = player.getEyePosition();
        return level.clip(new net.minecraft.world.level.ClipContext(
                from, to, net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, player)).getType()
                == net.minecraft.world.phys.HitResult.Type.MISS;
    }
}
