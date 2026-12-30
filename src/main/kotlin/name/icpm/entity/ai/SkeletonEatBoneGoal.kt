package name.icpm.entity.ai

import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import java.util.EnumSet

/**
 * MITE 骷髅"吃骨头回血"（R196 EntityAIMoveToRepairItem 移植）。
 * 空闲骷髅游荡到附近地上的骨头并吃掉（回复生命）；追猎中不生效。
 */
class SkeletonEatBoneGoal(private val mob: Mob) : Goal() {

    private var target: ItemEntity? = null
    private var recalcCooldown = 0

    init {
        setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK))
    }

    override fun canUse(): Boolean {
        if (mob.target != null) return false
        if (recalcCooldown > 0) {
            recalcCooldown--
            val t = target
            return t != null && !t.isRemoved
        }
        recalcCooldown = 20
        target = findBone()
        return target != null
    }

    override fun canContinueToUse(): Boolean {
        val t = target
        return t != null && !t.isRemoved && mob.target == null
    }

    override fun stop() {
        target = null
    }

    override fun tick() {
        val t = target ?: return
        mob.navigation.moveTo(t, 1.0)
        if (mob.distanceToSqr(t as Entity) < 2.25) {
            mob.heal(3.0f)
            t.discard()
            target = null
            recalcCooldown = 20
        }
    }

    private fun findBone(): ItemEntity? {
        val box = mob.boundingBox.inflate(8.0)
        val items = mob.level().getEntitiesOfClass(ItemEntity::class.java, box)
        return items.firstOrNull { isBone(it.item) }
    }

    private fun isBone(stack: ItemStack): Boolean = !stack.isEmpty && stack.item == Items.BONE
}
