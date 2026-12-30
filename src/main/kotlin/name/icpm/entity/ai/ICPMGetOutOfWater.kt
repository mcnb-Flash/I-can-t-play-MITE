package name.icpm.entity.ai

import net.minecraft.core.BlockPos
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.material.Fluids

/** MITE EntityAIGetOutOfWater（R196）：牲畜落水时前往附近干燥陆地。 */
class ICPMGetOutOfWater(mob: PathfinderMob, speedModifier: Double) : MoveToBlockGoal(mob, speedModifier, 16) {

    override fun canUse(): Boolean {
        if (mob.level().isClientSide) return false
        return mob.isInWater && super.canUse()
    }

    override fun canContinueToUse(): Boolean = mob.isInWater && super.canContinueToUse()

    override fun isValidTarget(level: LevelReader, pos: BlockPos): Boolean {
        if (level.getFluidState(pos).`is`(Fluids.WATER)) return false
        if (level.getFluidState(pos.below()).`is`(Fluids.WATER)) return false
        return level.getBlockState(pos).isAir && level.getBlockState(pos.below()).isSolid
    }
}
