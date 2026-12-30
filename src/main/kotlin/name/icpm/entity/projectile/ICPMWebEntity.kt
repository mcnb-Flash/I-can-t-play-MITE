package name.icpm.entity.projectile

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.Mth
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrowableItemProjectile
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
 * R196 `EntityWeb` 移植：蛛类吐出的网（判决源 `EntityWeb.java`）。
 *
 * 与「造成伤害的抛射物」不同，R196 的网命中后<b>不造成伤害</b>，而是<b>在目标处放置蜘蛛网方块</b>
 * 把目标困住（减速由蜘蛛网方块本身提供）：
 * - 命中生物（{@code EntityWeb.onImpact(EntityLivingBase, boolean)}，:34-66）：
 *   ① 若网自身燃烧 → 目标 {@code setFire(5)}；
 *   ② 依次尝试在【预测位置（lead=4）→ 当前脚下 → 包围盒内逐格】放置蜘蛛网，首个成功即止。
 * - 命中方块（:85-99）：火/岩浆旁 → 烧毁；液体 → 溅水消失；其余在命中格（或其相邻格）放网，失败则试上方一格。
 * - {@code setBlockToWebIfEmpty}（:112-148）：仅当目标格为<b>空气或单层雪</b>时才放置；
 *   若网燃烧，还会随机点燃一个相邻空气格，并点燃该格内的所有生物。
 *
 * <b>玩家实测冷知识</b>（b站 简玩jw / xieslime 等实测，聊天记录佐证）：
 * - 飞行中的网可以<b>被玩家近战打回</b>（"本质和恶魂发射的烈焰弹一样"，只是手太短基本打不到）——
 *   按恶魂火球同型实现：{@code isPickable = true} + 被击时沿攻击者视线重定向；
 * - 网命中正在<b>进食</b>的玩家 → 强行打断，手中的食物被打飞（"吐网+苹果飞出去"）；
 * - 网缠住上半身时<b>无法取出合成产物</b>（判决源实锤 {@code SlotCrafting.canPlayerCraftItem:186}
 *   调 {@code EntityPlayer.isUpperBodyInWeb}，:2762-2764）。
 *
 * 渲染复用 `ThrownItemRenderer`（按 `getDefaultItem()` = 蜘蛛网物品渲染）。
 */
class ICPMWebEntity : ThrowableItemProjectile {

    constructor(type: EntityType<out ICPMWebEntity>, level: Level) : super(type, level)

    constructor(
        type: EntityType<out ICPMWebEntity>,
        thrower: LivingEntity,
        level: Level,
        stack: ItemStack
    ) : super(type, thrower, level, stack)

    override fun getDefaultItem(): Item = Blocks.COBWEB.asItem()

    /** 玩家实测：飞行中的网可被近战选中（否则 GameRenderer 拾取永远略过抛射物）。 */
    override fun isPickable(): Boolean = true

    /**
     * 玩家实测：被近战命中时沿攻击者视线打回（同恶魂烈焰弹的反弹模式）。
     */
    override fun hurtServer(serverLevel: ServerLevel, source: DamageSource, amount: Float): Boolean {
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
            // 玩家实测：网命中正在进食的玩家 → 强行打断进食，食物被打飞
            if (target is Player && target.isUsingItem) {
                icpmKnockOutEatenFood(target)
            }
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
        // R196 只在成功放置时才 setDead；这里无条件回收，避免「放不下就永远飞着」的孤儿实体。
        discard()
    }

    /** 玩家实测：打断进食并把正在吃的食物沿网的方向弹飞（"吐网+苹果飞出去"）。 */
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

        /** R196 `setFire(5)` —— 5 秒 = 100 tick。 */
        private const val FIRE_TICKS = 100

        /**
         * R196 `EntityPlayer.isUpperBodyInWeb`（EntityPlayer.java:2762-2764）：
         * 包围盒从 脚+1.0 到顶部 范围内有蜘蛛网材质（isMaterialInBB）。
         * 被网缠住上半身时禁止取出合成产物（SlotCrafting.canPlayerCraftItem:186）。
         */
        @JvmStatic
        fun isUpperBodyInWeb(player: Player): Boolean {
            val bb = player.boundingBox
            val minX = floor(bb.minX).toInt()
            val maxX = floor(bb.maxX).toInt()
            val minZ = floor(bb.minZ).toInt()
            val maxZ = floor(bb.maxZ).toInt()
            val minY = floor(player.y + 1.0).toInt()
            val maxY = floor(bb.maxY).toInt()
            val level = player.level()
            for (y in minY..maxY) {
                for (x in minX..maxX) {
                    for (z in minZ..maxZ) {
                        if (level.getBlockState(BlockPos(x, y, z)).`is`(Blocks.COBWEB)) return true
                    }
                }
            }
            return false
        }

        /** R196 `EntityWeb.onImpact(EntityLivingBase elb_hit, boolean burning)`（:34-66）。 */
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

        /** R196 `setBlockToWebIfEmpty`（:112-148）。 */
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

        /** R196 `canReplaceBlockAt`（:103-110）：空气，或单层雪。 */
        private fun canReplaceBlockAt(level: Level, pos: BlockPos): Boolean {
            val state = level.getBlockState(pos)
            return state.isAir || state.`is`(Blocks.SNOW)
        }
    }
}
