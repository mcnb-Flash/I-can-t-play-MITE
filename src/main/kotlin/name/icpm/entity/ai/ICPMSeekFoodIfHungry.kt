package name.icpm.entity.ai

import name.icpm.entity.ICPMLivestock
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.level.LevelReader
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal

/**
 * MITE EntityAISeekFoodIfHungry（R196）移植
 * 动物饥饿时前往附近的草 / 高草觅食；靠近后由生理 tick 的 updateWellness 补充食物。
 */
class ICPMSeekFoodIfHungry(
    mob: PathfinderMob,
    speedModifier: Double,
    swimIfNecessary: Boolean
) : MoveToBlockGoal(mob, speedModifier, 16) {

    private val livestock = mob as ICPMLivestock

    init {
        // swimIfNecessary 保留签名兼容（MoveToBlockGoal 1.20.1 无该参数，由 searchFlags 控制）
    }

    override fun canUse(): Boolean {
        if (mob.level().isClientSide || livestock.isHungry()) {
            return super.canUse()
        }
        return false
    }

    override fun canContinueToUse(): Boolean = livestock.isHungry() && super.canContinueToUse()

    override fun isValidTarget(level: LevelReader, pos: BlockPos): Boolean =
        livestock.isFoodBlock(level.getBlockState(pos))
}
