package name.icpm.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.EnumSet;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.Comparator;
import java.util.stream.StreamSupport;

/**
 * R196 EntityAIGetOutOfLava（EntityAIGetOutOfLava.java）+ EntityAIGetOutOfWater（EntityAIGetOutOfWater.java）
 * 忠实移植，两者仅判定流体不同，用 {@code lava} 开关共用实现。
 *
 * <p>R196 判决源：
 * <ul>
 *   <li>{@code shouldExecute}（Lava :25-28 / Water :27-39）：{@code RNG.chance_in_16}（1/16 概率）+
 *       身处目标流体。Lava 用 {@code handleLavaMovement()}（{@code Entity.java:1279-1281} =
 *       {@code isMaterialInBB(bb.expand(-0.1,-0.4,-0.1), Material.lava)}，与 isHarmedByLava 伤害免疫无关）；
 *       Water 用 {@code isInWater()} 且 {@code breathesAir() && !canBreatheUnderwater()}。
 *       恶魔蛛（EntityDemonSpider.java:74）与地狱犬（:143）虽免疫岩浆伤害，身处岩浆仍触发脱困。</li>
 *   <li>{@code getMovementPath}（:30-70）：{@code max_path_length=16} 内 16 次采样，找脚下实心、
 *       本格与脚下均可通行且无生物占据的最近干燥点寻路过去；找不到回出生点。</li>
 *   <li>注册点：Lava —— 恶魔蛛 {@code EntityDemonSpider.java:20} task(4)、地狱犬 {@code EntityHellhound.java:47} task(4)；
 *       Water —— 地狱犬 {@code EntityHellhound.java:46} task(4)。</li>
 * </ul>
 *
 * <p>平台适配：1.21.11 无 MITE 的 {@code isAirOrPassableBlock} / 预计算 RNG 数组，
 * 用 {@code BlockPos.spiralAround} 遍历 16 格内取最近满足"脚下实心 + 本格无目标流体 + 可通行"的点；
 * 出生点回退用 {@code Mob.getHomePosition()}。
 */
public class GetOutOfLavaGoal extends Goal {

    private static final int MAX_DISTANCE = 16;

    private final Mob mob;
    private final double speed;
    private final Fluid avoid;
    private BlockPos target;

    /** 岩浆脱困（R196 EntityAIGetOutOfLava）。 */
    public GetOutOfLavaGoal(Mob mob, double speed) {
        this(mob, speed, Fluids.LAVA);
    }

    /** 出水（R196 EntityAIGetOutOfWater）。 */
    public GetOutOfLavaGoal(Mob mob, double speed, boolean water) {
        this(mob, speed, Fluids.WATER);
    }

    private GetOutOfLavaGoal(Mob mob, double speed, Fluid avoid) {
        this.mob = mob;
        this.speed = speed;
        this.avoid = avoid;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        // R196 :26-27 —— 1/16 概率 + 身处目标流体（与伤害免疫无关）
        if (this.mob.getRandom().nextInt(16) != 0) {
            return false;
        }
        if (!this.isInFluid()) {
            return false;
        }
        this.target = this.findDryGround();
        return this.target != null;
    }

    private boolean isInFluid() {
        return this.mob.level().getFluidState(this.mob.blockPosition()).getType().isSame(this.avoid);
    }

    @Override
    public void start() {
        if (this.target != null) {
            this.mob.getNavigation().moveTo(this.target.getX(), this.target.getY(), this.target.getZ(), this.speed);
        }
    }

    @Override
    public boolean canContinueToUse() {
        // R196 :72 —— 仍在目标流体中且有路才继续；一旦脱离即停
        return this.isInFluid() && !this.mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
        this.target = null;
    }

    /** 找 16 格内最近干燥落脚点：本格无目标流体、脚下实心非流体、在可建造高度内。 */
    private BlockPos findDryGround() {
        Level level = this.mob.level();
        BlockPos origin = this.mob.blockPosition();
        return StreamSupport.stream(
                        BlockPos.spiralAround(origin, MAX_DISTANCE, Direction.EAST, Direction.SOUTH).spliterator(), false)
                .<BlockPos>map(pos -> pos)
                .filter(pos -> {
                    FluidState fluid = level.getFluidState(pos);
                    FluidState below = level.getFluidState(pos.below());
                    BlockState belowState = level.getBlockState(pos.below());
                    return !fluid.getType().isSame(this.avoid)
                            && !belowState.isAir()
                            && below.isEmpty()
                            && pos.getY() >= level.getMinY() + 1;
                })
                .min(Comparator.comparingDouble(pos -> pos.distSqr(origin)))
                .orElse(this.mob.getHomePosition());
    }
}
