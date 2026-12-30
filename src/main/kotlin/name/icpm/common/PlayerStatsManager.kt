package name.icpm.common

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.player.Player

/**
 * ICPM 玩家属性管理器
 *
 * 血量与饱食度上限机制：
 * - 初始上限：6点（3颗心/3个鸡腿）
 * - 每升高5级经验等级增加2点上限
 * - 最高上限：20点（10颗心/10个鸡腿）
 */
object PlayerStatsManager {
    const val MIN_MAX_HEALTH = 6.0f
    const val MAX_MAX_HEALTH = 20.0f
    const val MIN_MAX_FOOD = 6
    const val MAX_MAX_FOOD = 20
    const val LEVELS_PER_INCREASE = 5
    const val INCREASE_AMOUNT = 2

    @JvmStatic
    fun calculateMaxHealth(experienceLevel: Int): Float {
        val increases = experienceLevel / LEVELS_PER_INCREASE
        val maxHealth = MIN_MAX_HEALTH + increases * INCREASE_AMOUNT
        return maxHealth.coerceIn(MIN_MAX_HEALTH, MAX_MAX_HEALTH)
    }

    @JvmStatic
    fun calculateMaxFood(experienceLevel: Int): Int {
        val increases = experienceLevel / LEVELS_PER_INCREASE
        val maxFood = MIN_MAX_FOOD + increases * INCREASE_AMOUNT
        return maxFood.coerceIn(MIN_MAX_FOOD, MAX_MAX_FOOD)
    }

    @JvmStatic
    fun updatePlayerStats(player: Player) {
        // 用 ICPM 经验体系的等级（以 totalExperience 为准）计算上限，
        // 不依赖 player.experienceLevel（那是 syncToVanilla 之后才写入的显示值，
        // 在 addExperience 中途调用时仍是旧等级，会导致本帧上限校正到错误值）。
        val level = ICPMExperience.getExperienceLevel(player.totalExperience)
        val maxHealth = calculateMaxHealth(level)
        val maxFood = calculateMaxFood(level)

        val attribute = player.getAttribute(Attributes.MAX_HEALTH)
        if (attribute != null) {
            val currentValue = attribute.baseValue
            if (currentValue.toFloat() != maxHealth) {
                attribute.baseValue = maxHealth.toDouble()
                if (player.health > maxHealth) {
                    player.setHealth(maxHealth)
                }
            }
        }

        val foodData = player.foodData
        if (foodData.foodLevel > maxFood) {
            foodData.setFoodLevel(maxFood)
        }
        // R196 EntityPlayer.addExperience 降级分支：按新等级上限钳制 satiation/nutrition 双槽；
        // 否则 ICPMFoodStats.tick 每帧 syncToFoodData 会把显示层 foodLevel 覆盖回旧上限
        ICPMFoodStats.clampToLimit(player, maxFood)
    }

    @JvmStatic
    fun canEat(player: Player): Boolean {
        val maxFood = calculateMaxFood(player.experienceLevel)
        val foodData = player.foodData
        return foodData.foodLevel < maxFood || foodData.saturationLevel < foodData.foodLevel.toFloat()
    }
}
