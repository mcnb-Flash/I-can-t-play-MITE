package name.icpm.common

import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.ai.goal.GoalSelector

/**
 * 跨类安全访问 [Mob] 的 goalSelector（protected 字段；Forge 1.20.1 移植）。
 *
 * 不用 Mixin @Shadow：goalSelector 声明于父类 Mob，在子类 mixin 中 @Shadow 会运行期抛
 * InvalidMixinException。实现：静态反射缓存 [Mob] 中类型为 [GoalSelector] 的字段
 * （按类型匹配，避免依赖会被重映射的字段名字符串）。
 */
object MobGoalSelectorAccess {

    private val goalSelectorField: java.lang.reflect.Field? = run {
        var found: java.lang.reflect.Field? = null
        for (f in Mob::class.java.declaredFields) {
            if (f.type == GoalSelector::class.java) {
                f.isAccessible = true
                found = f
                break
            }
        }
        found
    }

    /** 返回目标 [GoalSelector]；异常或未找到时返回 null（调用方需防空）。 */
    fun get(mob: Mob?): GoalSelector? {
        val field = goalSelectorField ?: return null
        if (mob == null) return null
        return try {
            @Suppress("UNCHECKED_CAST")
            field.get(mob) as GoalSelector?
        } catch (e: IllegalAccessException) {
            null
        }
    }
}
