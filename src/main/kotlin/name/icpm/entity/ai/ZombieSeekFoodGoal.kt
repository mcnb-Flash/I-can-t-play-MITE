package name.icpm.entity.ai

import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import java.util.EnumSet

/**
 * MITE 僵尸"寻食生肉"（R196 EntityAIMoveToFoodItem 移植）。
 * 空闲僵尸游荡到附近地上的生肉并吃掉（回复生命）；追猎中不生效。
 */
class ZombieSeekFoodGoal(private val mob: Mob) : Goal() {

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
        target = findMeat()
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
            mob.heal(4.0f)
            t.discard()
            target = null
            recalcCooldown = 20
        }
    }

    private fun findMeat(): ItemEntity? {
        val box = mob.boundingBox.inflate(8.0)
        val items = mob.level().getEntitiesOfClass(ItemEntity::class.java, box)
        return items.firstOrNull { isRawMeat(it.item) }
    }

    private fun isRawMeat(stack: ItemStack): Boolean = !stack.isEmpty && RAW_MEATS.contains(stack.item)

    companion object {
        private val RAW_MEATS: Set<Item> = setOf(
            Items.ROTTEN_FLESH,
            Items.BEEF, Items.PORKCHOP, Items.CHICKEN, Items.MUTTON, Items.RABBIT,
            Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH
        )
    }
}
