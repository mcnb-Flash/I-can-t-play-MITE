package name.icpm.entity.ai

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelReader

/**
 * MITE EntityAISeekShelterFromRain（R196）移植
 * 下雨且当前暴露在天空下时，前往有遮蔽（看不见天）的位置躲雨。
 */
class ICPMSeekShelterFromRain(
    mob: PathfinderMob,
    speedModifier: Double,
    swimIfNecessary: Boolean
) : MoveToBlockGoal(mob, speedModifier, 16) {

    init {
        // swimIfNecessary 保留签名兼容（1.20.1 MoveToBlockGoal 无该参数）
    }

    override fun canUse(): Boolean {
        if (mob.level().isClientSide) {
            return false
        }
        val level: Level = mob.level()
        val p: BlockPos = mob.blockPosition()
        return level.isRaining && level.canSeeSky(p) && super.canUse()
    }

    override fun canContinueToUse(): Boolean {
        val level: Level = mob.level()
        val p: BlockPos = mob.blockPosition()
        return level.isRaining && level.canSeeSky(p) && super.canContinueToUse()
    }

    override fun isValidTarget(level: LevelReader, pos: BlockPos): Boolean = !level.canSeeSky(pos)
}
