package name.icpm.entity.ai

import name.icpm.entity.ICPMLivestock
import net.minecraft.core.BlockPos
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.goal.MoveToBlockGoal
import net.minecraft.world.level.LevelReader

/**
 * MITE EntityAISeekOpenSpaceIfCrowded（R196）移植
 * 动物所处位置过于拥挤（非户外或附近生物过多）时，前往开阔处。
 */
class ICPMSeekOpenSpaceIfCrowded(mob: PathfinderMob, speedModifier: Double) :
    MoveToBlockGoal(mob, speedModifier, 16) {

    private val livestock = mob as ICPMLivestock

    override fun canUse(): Boolean {
        if (mob.level().isClientSide) {
            return false
        }
        val p: BlockPos = mob.blockPosition()
        return livestock.isCrowded(p.x, p.y, p.z) && super.canUse()
    }

    override fun canContinueToUse(): Boolean {
        val p: BlockPos = mob.blockPosition()
        return livestock.isCrowded(p.x, p.y, p.z) && super.canContinueToUse()
    }

    override fun isValidTarget(level: LevelReader, pos: BlockPos): Boolean =
        !livestock.isCrowded(pos.x, pos.y, pos.z)
}
