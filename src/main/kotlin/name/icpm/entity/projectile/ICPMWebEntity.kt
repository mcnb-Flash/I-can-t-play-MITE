package name.icpm.entity.projectile

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.Mth
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.ThrowableItemProjectile
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import kotlin.math.floor

/**
 * R196 `EntityWeb` 移植：蛛类吐出的网。命中不造成伤害，而是在目标处放置蜘蛛网把目标困住。
 * 玩家实测：飞行中的网可被近战打回；网命中正在进食的玩家会强行打断。
 */
class ICPMWebEntity : ThrowableItemProjectile {

    constructor(type: EntityType<ICPMWebEntity>, level: Level) : super(type, level)

    constructor(type: EntityType<ICPMWebEntity>, thrower: LivingEntity, level: Level, stack: ItemStack) :
        super(type, thrower, level) {
        setItem(stack)
    }

    override fun getDefaultItem(): Item = Blocks.COBWEB.asItem()

    /** 飞行中的网可被近战选中（否则 GameRenderer 拾取永远略过抛射物）。 */
    override fun isPickable(): Boolean = true

    /** 被近战命中时沿攻击者视线打回（同恶魂烈焰弹的反弹模式）。 */
    override fun hurt(source: DamageSource, amount: Float): Boolean {
        val attacker = source.entity
        if (attacker != null) {
            val look = attacker.lookAngle
            this.shoot(look.x, look.y, look.z, 0.8f, 0.0f)
        }
        return true
    }

    override fun onHitEntity(hitResult: EntityHitResult) {
        super.onHitEntity(hitResult)
        val target = hitResult.entity
        if (!level().isClientSide && target is LivingEntity) {
            if (target is Player && target.isUsingItem) icpmKnockOutEatenFood(target)
            impactOn(level(), target, this.isOnFire)
        }
    }

    override fun onHitBlock(hitResult: BlockHitResult) {
        super.onHitBlock(hitResult)
        if (level().isClientSide) return
        var pos = hitResult.blockPos
        if (!canReplaceBlockAt(level(), pos)) pos = pos.relative(hitResult.direction)
        if (!setBlockToWebIfEmpty(level(), pos, this.isOnFire)) {
            setBlockToWebIfEmpty(level(), pos.above(), this.isOnFire)
        }
    }

    override fun onHit(hitResult: HitResult) {
        super.onHit(hitResult)
        discard()
    }

    /** 玩家实测：打断进食并把正在吃的食物沿网的方向弹飞。 */
    private fun icpmKnockOutEatenFood(player: Player) {
        val hand = player.usedItemHand
        val food = player.getItemInHand(hand)
        if (food.isEmpty) return
        player.stopUsingItem()
        player.setItemInHand(hand, ItemStack.EMPTY)
        val thrown = player.drop(food, true)
        thrown?.setDeltaMovement(this.deltaMovement.normalize().scale(0.4).add(0.0, 0.1, 0.0))
    }

    companion object {

        private const val FIRE_TICKS = 100

        private fun impactOn(level: Level, target: LivingEntity, burning: Boolean): Boolean {
            if (burning) target.setRemainingFireTicks(FIRE_TICKS)

            val feet = target.blockPosition()
            val lead = 4
            val predictedX = Mth.floor(target.x + target.deltaMovement.x * lead)
            val predictedZ = Mth.floor(target.z + target.deltaMovement.z * lead)
            if ((predictedX != feet.x || predictedZ != feet.z)
                && setBlockToWebIfEmpty(level, BlockPos(predictedX, feet.y, predictedZ), burning)
            ) return true

            if (setBlockToWebIfEmpty(level, feet, burning)) return true

            val bb = target.boundingBox
            for (y in Mth.floor(bb.minY)..Mth.floor(bb.maxY)) {
                for (x in Mth.floor(bb.minX)..Mth.floor(bb.maxX)) {
                    for (z in Mth.floor(bb.minZ)..Mth.floor(bb.maxZ)) {
                        if (setBlockToWebIfEmpty(level, BlockPos(x, y, z), burning)) return true
                    }
                }
            }
            return false
        }

        private fun setBlockToWebIfEmpty(level: Level, pos: BlockPos, burning: Boolean): Boolean {
            if (!canReplaceBlockAt(level, pos)) return false
            if (!level.setBlock(pos, Blocks.COBWEB.defaultBlockState(), 3)) return false

            if (burning) {
                val airNeighbours = Direction.values()
                    .map { pos.relative(it) }
                    .filter { level.getBlockState(it).isAir }
                if (airNeighbours.isNotEmpty()) {
                    val pick = airNeighbours[level.random.nextInt(airNeighbours.size)]
                    level.setBlock(pick, Blocks.FIRE.defaultBlockState(), 3)
                    val box = AABB(
                        pos.x.toDouble(), pos.y.toDouble(), pos.z.toDouble(),
                        (pos.x + 1).toDouble(), (pos.y + 1).toDouble(), (pos.z + 1).toDouble()
                    )
                    level.getEntitiesOfClass(LivingEntity::class.java, box)
                        .forEach { it.setRemainingFireTicks(FIRE_TICKS) }
                }
            }
            return true
        }

        private fun canReplaceBlockAt(level: Level, pos: BlockPos): Boolean {
            val state = level.getBlockState(pos)
            return state.isAir || state.`is`(Blocks.SNOW)
        }
    }
}
