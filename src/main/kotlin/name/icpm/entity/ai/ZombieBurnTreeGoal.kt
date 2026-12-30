package name.icpm.entity.ai

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.world.entity.monster.Zombie
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState

/**
 * MITE 僵尸"烧树"（R196 EntityAIMoveToTree 移植）。
 * 空闲僵尸游荡到附近树叶 / 原木并破坏之；追猎中不烧树。
 */
class ZombieBurnTreeGoal(private val zombie: Zombie, speedModifier: Double) :
    MoveToBlockGoal(zombie, speedModifier, 16) {

    override fun canUse(): Boolean = zombie.target == null && super.canUse()

    override fun canContinueToUse(): Boolean = zombie.target == null && super.canContinueToUse()

    override fun isValidTarget(level: LevelReader, pos: BlockPos): Boolean {
        val state = level.getBlockState(pos)
        return state.`is`(BlockTags.LEAVES) || state.`is`(BlockTags.LOGS)
    }

    override fun tick() {
        super.tick()
        if (isReachedTarget && zombie.level() is ServerLevel) {
            val sl = zombie.level() as ServerLevel
            val target = moveToTarget
            val state: BlockState = sl.getBlockState(target)
            sl.levelEvent(2001, target, Block.getId(state))
            sl.destroyBlock(target, true, zombie, 0)
        }
    }
}
