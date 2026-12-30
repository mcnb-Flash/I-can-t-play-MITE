package name.icpm.entity.ai

import net.minecraft.world.entity.PathfinderMob
import net.minecraft.world.entity.ai.goal.Goal
import net.minecraft.world.entity.ai.util.DefaultRandomPos
import net.minecraft.world.phys.Vec3
import java.util.EnumSet

/**
 * R196 EntityAIFleeAttackerOrPanic 的"被同伴惊吓"分支（isSpooked 触发的随机乱跑）。
 *
 * 直接被攻击的个体由原版 PanicGoal 接管（优先度更高），本目标只负责"被同伴传染惊吓、
 * 但自身并未受伤"的同类——使其在 spooked_until 期间随机四散奔逃，并向外继续传染，
 * 形成整群连锁惊吓。复刻 R196：随机方向快跑，疑似路径完成时重新选点。
 */
class ICPMFleeWhenSpooked(private val mob: PathfinderMob, private val speed: Double) : Goal() {

    private var repathTimer = 0

    init {
        setFlags(EnumSet.of(Goal.Flag.MOVE))
    }

    private fun isSpooked(): Boolean {
        val livestock = mob as name.icpm.entity.ICPMLivestock
        return livestock.isSpooked()
    }

    override fun canUse(): Boolean = isSpooked()

    override fun start() {
        this.repathTimer = 0
    }

    override fun canContinueToUse(): Boolean = isSpooked()

    override fun tick() {
        if (--this.repathTimer <= 0 || mob.navigation.isDone) {
            val target: Vec3? = DefaultRandomPos.getPos(mob, 8, 4)
            if (target != null) {
                mob.navigation.moveTo(target.x, target.y, target.z, this.speed)
            }
            this.repathTimer = 10 + mob.random.nextInt(10)
        }
    }

    override fun stop() {
        mob.navigation.stop()
    }

    override fun requiresUpdateEveryTick(): Boolean = true
}
