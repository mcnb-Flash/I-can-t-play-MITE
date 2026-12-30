package name.icpm.entity.ai;

import net.minecraft.core.BlockPos;
import java.util.EnumSet;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * R196 EntityAISeekLitTorch（src_deobf/EntityAISeekLitTorch.java）忠实移植。
 *
 * <p>R196 判决源：
 * <ul>
 *   <li>{@code shouldExecute}（:36-39）：{@code rand.nextInt(instanceof EntityShadow ? 40 : 200) <= 0}
 *       —— 暗影 1/40、其余（隐形追猎者）1/200 概率触发。</li>
 *   <li>{@code findPathToLitTorch}（:41-68）：16 格内找 torchWood / torchRedstoneActive / pumpkinLantern
 *       三类方块（{@code block_ids}），取最近候选，寻路到其坐标（max_distance=16），
 *       要求终点 {@code isNearLitTorch}（终点周围 1 格内有这三类方块）。</li>
 *   <li>{@code continueExecuting}（:71-73）：{@code !navigator.noPath()}；
 *       {@code startExecuting}（:76-78）：{@code navigator.setPath(path, speed)}；
 *       {@code resetTask}（:81-83）：{@code clearPathEntity()}。</li>
 * </ul>
 *
 * <p>平台适配：1.21.11 无 MITE 魔改的 {@code getNearestBlockCandidates} / {@code isNearLitTorch}，
 * 用 {@link BlockPos#findClosestMatch} 取 16 格内最近匹配方块，{@code navigation.moveTo} 寻路。
 * 熄灭动作仍由实体 tick 里既有的 {@code tryDisableNearbyLightSource}（等价 R196 onLivingUpdate）
 * 在靠近后完成——本 Goal 只负责"主动寻路靠近"，与 R196 的职责划分一致。
 */
public class SeekLitTorchGoal extends Goal {

    private static final int MAX_DISTANCE = 16;

    private final Mob mob;
    private final double speed;
    private final int checkInterval;

    public SeekLitTorchGoal(Mob mob, double speed, boolean isShadow) {
        this.mob = mob;
        this.speed = speed;
        // R196 :38 —— 暗影 40，其余（隐形追猎者）200
        this.checkInterval = isShadow ? 40 : 200;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (this.mob.getTarget() != null) {
            return false;
        }
        if (this.mob.getRandom().nextInt(this.checkInterval) != 0) {
            return false;
        }
        return this.findTorch() != null;
    }

    @Override
    public void start() {
        BlockPos torch = this.findTorch();
        if (torch != null) {
            // moveTo 会在目标不可达时返回 false 且不设路径，等价于 R196 path==null 的情况
            this.mob.getNavigation().moveTo(torch.getX(), torch.getY(), torch.getZ(), this.speed);
        }
    }

    @Override
    public boolean canContinueToUse() {
        // R196 :71-73 —— 有路就继续；到位后 isDone，交回被动熄灯
        return !this.mob.getNavigation().isDone();
    }

    @Override
    public void stop() {
        this.mob.getNavigation().stop();
    }

    /** R196 isNearLitTorch 的三类方块集合（:44-45 block_ids）。 */
    private static boolean isLitTorch(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.TORCH || b == Blocks.WALL_TORCH
                || b == Blocks.REDSTONE_TORCH || b == Blocks.REDSTONE_WALL_TORCH
                || b == Blocks.JACK_O_LANTERN;
    }

    private BlockPos findTorch() {
        Level level = this.mob.level();
        BlockPos origin = this.mob.blockPosition();
        Optional<BlockPos> found = BlockPos.findClosestMatch(origin, MAX_DISTANCE, MAX_DISTANCE / 4,
                pos -> isLitTorch(level.getBlockState(pos)));
        return found.orElse(null);
    }
}
