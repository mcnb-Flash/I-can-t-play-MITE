package name.icpm.common

import name.icpm.common.ICPMMoonPhase
import name.icpm.common.MobGoalSelectorAccess
import name.icpm.entity.monster.BoneLordEntity
import kotlin.jvm.JvmField
import net.minecraft.world.entity.ai.attributes.AttributeInstance
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.BreakDoorGoal
import net.minecraft.world.entity.monster.AbstractSkeleton
import java.lang.reflect.Field
import java.util.Collections
import java.util.WeakHashMap
import java.util.function.Predicate

/**
 * 骷髅 frenzy 跨类共享状态（WeakHashMap 范式，仿 [ZombieMiteState]/[LivestockState]）。
 *
 * 为什么需要静态表：[SkeletonFrenzyTickForgeMixin] 挂在 [net.minecraft.world.entity.LivingEntity.tick]
 * 上驱动每 tick 逻辑，状态经本表跨 mixin 共享。
 *
 * 逻辑（R196 骨王灵感 + 血月叠加 忠实移植）：
 *  - 骨王灵感：附近 16 格内有 [BoneLordEntity] → 移速 ×1.2 + 100% 近战 + 破门 ×2；
 *  - 血月叠加：当夜 → 100% 近战 + 破门 ×2（速度由全局 Speed I 提供，不重复叠加）；
 *  - 远程 CD ×0.67 为基线 buff（见 SkeletonFrenzyForgeMixin 对 setMinAttackInterval 的重定向）。
 */
object SkeletonFrenzyState {

    class Entry {
        @JvmField var boneLordNear = false
        @JvmField var wasFrenzied = false
        @JvmField var wasBoneLord = false
        @JvmField var scanTimer = 0
        @JvmField var breakDoorGoal: BreakDoorGoal? = null
        @JvmField var speedModifier: AttributeModifier? = null
    }

    private const val FRENZY_SPEED_ID = "icpm:frenzy.speed"
    private const val BONE_LORD_RADIUS = 16.0
    private val DEFAULT_DOOR_BREAK_TIME: Int = readDefaultDoorBreakTime()

    private val MAP: MutableMap<AbstractSkeleton, Entry> =
        Collections.synchronizedMap(WeakHashMap())

    fun get(sk: AbstractSkeleton): Entry = MAP.computeIfAbsent(sk) { Entry() }

    fun tick(self: AbstractSkeleton) {
        val e = get(self)
        if (e.scanTimer > 0) {
            e.scanTimer--
        } else {
            e.boneLordNear = scanBoneLord(self)
            e.scanTimer = 20
        }
        val boneLord = e.boneLordNear
        val frenzied = ICPMMoonPhase.isBloodMoonNight(self.level()) || boneLord

        // 移速 ×1.2：仅"骨王灵感"触发。血月速度由全局 Speed I 提供，此处不重复叠加。
        if (boneLord != e.wasBoneLord) {
            val speed: AttributeInstance? = self.getAttribute(Attributes.MOVEMENT_SPEED)
            if (speed != null) {
                if (e.speedModifier != null) {
                    speed.removeModifier(e.speedModifier)
                    e.speedModifier = null
                }
                if (boneLord) {
                    e.speedModifier = AttributeModifier(
                        FRENZY_SPEED_ID, 0.2, AttributeModifier.Operation.MULTIPLY_BASE
                    )
                    speed.addTransientModifier(e.speedModifier)
                }
            }
            e.wasBoneLord = boneLord
        }

        // 破门 ×2（破门耗时减半即速度 ×2）：骨王或血月均触发。
        if (frenzied != e.wasFrenzied) {
            val gs = MobGoalSelectorAccess.get(self)
            if (frenzied && e.breakDoorGoal == null) {
                e.breakDoorGoal = BreakDoorGoal(
                    self,
                    Math.max(1, DEFAULT_DOOR_BREAK_TIME / 2),
                    Predicate<net.minecraft.world.Difficulty> { true }
                )
                if (gs != null) {
                    gs.addGoal(0, e.breakDoorGoal)
                }
            } else if (!frenzied && e.breakDoorGoal != null) {
                if (gs != null) {
                    gs.removeGoal(e.breakDoorGoal)
                }
                e.breakDoorGoal = null
                self.reassessWeaponGoal()
            }
            e.wasFrenzied = frenzied
        }
    }

    private fun scanBoneLord(self: AbstractSkeleton): Boolean {
        val list = self.level().getEntitiesOfClass(
            BoneLordEntity::class.java, self.boundingBox.inflate(BONE_LORD_RADIUS)
        )
        return list.isNotEmpty()
    }

    private fun readDefaultDoorBreakTime(): Int {
        return try {
            val f: Field = BreakDoorGoal::class.java.getDeclaredField("DEFAULT_DOOR_BREAK_TIME")
            f.isAccessible = true
            (f.get(null) as Int)
        } catch (e: Exception) {
            240
        }
    }
}
