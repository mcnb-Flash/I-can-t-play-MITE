package name.icpm.entity.ai

import name.icpm.entity.ICPMLivestock
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal
import net.minecraft.world.level.LevelReader

/**
 * MITE EntityAISeekWaterIfThirsty（R196）移植
 * 动物口渴时前往附近水源（水 / 雪 / 炼药锅）饮水；靠近后由 updateWellness 补充水分。
 */
class ICPMSeekWaterIfThirsty(
    mob: PathfinderMob,
    speedModifier: Double,
    swimIfNecessary: Boolean
) : MoveToBlockGoal(mob, speedModifier, 16) {

    private val livestock = mob as ICPMLivestock

    init {
        // swimIfNecessary 保留签名兼容（1.20.1 MoveToBlockGoal 无该参数）
    }

    override fun canUse(): Boolean {
        if (mob.level().isClientSide || livestock.isThirsty()) {
            return super.canUse()
        }
        return false
    }

    override fun canContinueToUse(): Boolean = livestock.isThirsty() && super.canContinueToUse()

    override fun isValidTarget(level: LevelReader, pos: BlockPos): Boolean =
        livestock.isWaterSource(pos)
}
