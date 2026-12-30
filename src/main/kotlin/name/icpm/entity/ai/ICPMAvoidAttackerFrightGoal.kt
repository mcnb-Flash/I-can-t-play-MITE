package name.icpm.entity.ai

import name.icpm.entity.LivestockState
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.animal.Animal
import net.minecraft.world.phys.Vec3
import java.util.EnumSet

/**
 * R196 EntityCreature 的"定向逃跑"分支（findPathAwayFromXYZ + considerFleeing/considerStopFleeing）。
 *
 * 与 [ICPMFleeWhenSpooked]（被同伴惊吓后的随机乱跑）不同，本目标在动物
 * 重伤且攻击者临近时（[LivestockState.considerFleeing] 已置 hasDecidedToFlee），
 * 沿"远离攻击者"的方向持续寻路逃窜，直到不再重伤或攻击者远离（considerStopFleeing）。
 * 逃跑期间附加移动速度加成（R196 的 field_110181_i "Fleeing speed bonus"）。
 *
 * 仅由牲畜挂载逻辑在确认是牲畜（Cow/Pig/Sheep/Chicken）后注册，
 * 且优先级（2）高于随机惊慌（3），故同时被惊吓与重伤逃跑时优先定向逃离攻击者。
 */
class ICPMAvoidAttackerFrightGoal(private val mob: PathfinderMob, private val speed: Double) : Goal() {

    private fun st(): LivestockState = LivestockState.get(mob)

    private fun asAnimal(): Animal = mob as Animal

    private fun attacker(): LivingEntity? = st().getFleeAttacker(asAnimal())

    init {
        setFlags(EnumSet.of(Goal.Flag.MOVE))
    }

    override fun canUse(): Boolean {
        val a = attacker()
        if (a == null) {
            st().hasDecidedToFlee = false
            return false
        }
        if (!st().hasDecidedToFlee) {
            return false
        }
        if (st().considerStopFleeing(asAnimal(), a)) {
            return false
        }
        return true
    }

    override fun start() {
        this.repathTimer = 0
        val ai = mob.getAttribute(Attributes.MOVEMENT_SPEED)
        ai?.addTransientModifier(FLEE_SPEED)
    }

    override fun canContinueToUse(): Boolean = canUse()

    override fun stop() {
        val ai = mob.getAttribute(Attributes.MOVEMENT_SPEED)
        ai?.removeModifier(FLEE_SPEED)
        mob.navigation.stop()
    }

    private var repathTimer = 0

    override fun tick() {
        val a = attacker() ?: return
        if (--this.repathTimer <= 0 || mob.navigation.isDone) {
            var dir = Vec3(mob.x - a.x, 0.0, mob.z - a.z)
            var len = dir.length()
            if (len < 1.0E-4) {
                val ang = mob.random.nextDouble() * Math.PI * 2.0
                dir = Vec3(Math.cos(ang), 0.0, Math.sin(ang))
                len = 1.0
            }
            dir = dir.scale((14.0 + mob.random.nextDouble() * 8.0) / len)
            val target = mob.position().add(dir)
            mob.navigation.moveTo(target.x, target.y, target.z, this.speed)
            this.repathTimer = 10 + mob.random.nextInt(10)
        }
    }

    override fun requiresUpdateEveryTick(): Boolean = true

    companion object {
        private val FLEE_SPEED = AttributeModifier(
            "icpm:flee_speed", 1.0,
            AttributeModifier.Operation.MULTIPLY_TOTAL
        )
    }
}
