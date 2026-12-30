package name.icpm.common

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import java.util.HashMap
import kotlin.math.pow

/**
 * 火焰烧肉 —— R196 EntityItem 火焰灼烧烹饪的忠实移植（Forge 1.20.1）。
 *
 * 生食掉落物持续受火焰灼烧：cooking_progress += fireDamage×3，满 100 → 转熟食、滋滋声、掉经验；
 * 并给周边火方块排程 10t 后 tryExtinguishByItems（该火上可烹饪生食 <2 不灭 / ≥2 概率灭 / >15 强制灭）。
 *
 * 说明：每 tick 的烹饪进度累积由 ItemEntityMixin 驱动（mixin 批次），本类提供 completeCook /
 * isOnHeat / onServerTick（灭火）等被调用方。
 */
object BurningCookingHandler {

    const val COOK_RATE = 3.0f
    const val COOK_THRESHOLD = 100.0f
    private const val EXTINGUISH_DELAY_TICKS = 10L

    private val RAW_TO_COOKED: Map<Item, Item> = mapOf(
        Items.BEEF to Items.COOKED_BEEF,
        Items.PORKCHOP to Items.COOKED_PORKCHOP,
        Items.CHICKEN to Items.COOKED_CHICKEN,
        Items.RABBIT to Items.COOKED_RABBIT,
        Items.MUTTON to Items.COOKED_MUTTON,
        Items.COD to Items.COOKED_COD,
        Items.SALMON to Items.COOKED_SALMON,
        Items.POTATO to Items.BAKED_POTATO,
        Items.KELP to Items.DRIED_KELP
    )

    private val RAW_TO_XP: Map<Item, Int> = mapOf(
        Items.BEEF to 4, Items.PORKCHOP to 3, Items.CHICKEN to 3, Items.RABBIT to 0,
        Items.MUTTON to 2, Items.COD to 3, Items.SALMON to 4, Items.POTATO to 0, Items.KELP to 0
    )

    private val PENDING_EXTINGUISH: MutableMap<String, Long> = HashMap()

    fun getCooked(raw: Item): Item? = RAW_TO_COOKED[raw]

    fun isRawFood(item: Item): Boolean = RAW_TO_COOKED.containsKey(item)

    private fun getXp(raw: Item): Int = RAW_TO_XP[raw] ?: 0

    /** 是否处于 / 紧邻燃烧方块。 */
    fun isOnHeat(level: Level, pos: BlockPos): Boolean {
        if (isBurningAt(level, pos)) return true
        for (d in Direction.values()) {
            if (isBurningAt(level, pos.relative(d))) return true
        }
        return false
    }

    private fun isBurningAt(level: Level, pos: BlockPos): Boolean =
        level.getBlockState(pos).`is`(ICPMTags.BURNING_BLOCKS)

    /** 烤熟：转熟食、滋滋声、掉经验、并给四周火方块排程灭火。 */
    fun completeCook(entity: ItemEntity) {
        val level = entity.level()
        val stack = entity.item
        val cooked = getCooked(stack.item) ?: return

        entity.item = ItemStack(cooked, stack.count)

        if (cooked != Items.BAKED_POTATO && cooked != Items.DRIED_KELP) {
            level.playSound(null, entity.blockPosition(), SoundEvents.FIRE_EXTINGUISH,
                SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.4f + 0.8f)
        }

        val xp = getXp(stack.item)
        if (xp > 0) {
            val orb = ExperienceOrb(level, entity.x, entity.y + 0.5, entity.z, xp)
            (level as ServerLevel).addFreshEntity(orb)
        }

        val base = entity.blockPosition()
        for (dy in -1..0) {
            for (dx in -1..1) {
                for (dz in -1..1) {
                    val p = base.offset(dx, dy, dz)
                    if (level.getBlockState(p).`is`(Blocks.FIRE)) {
                        scheduleExtinguish(level as ServerLevel, p)
                    }
                }
            }
        }
    }

    private fun scheduleExtinguish(level: ServerLevel, firePos: BlockPos) {
        val key = level.dimension().toString() + "_" + firePos.asLong()
        PENDING_EXTINGUISH[key] = level.gameTime + EXTINGUISH_DELAY_TICKS
    }

    /** 每服务端 tick：到期执行 tryExtinguishByItems。 */
    fun onServerTick(server: MinecraftServer) {
        if (PENDING_EXTINGUISH.isEmpty()) return
        for (level in server.allLevels) {
            val dim = level.dimension().toString()
            val now = level.gameTime
            val it = PENDING_EXTINGUISH.entries.iterator()
            while (it.hasNext()) {
                val e = it.next()
                if (!e.key.startsWith(dim + "_")) continue
                if (e.value > now) continue
                it.remove()
                val firePos = BlockPos.of(e.key.substring(dim.length + 1).toLong())
                if (!level.getBlockState(firePos).`is`(Blocks.FIRE)) continue
                tryExtinguishByItems(level, firePos)
            }
        }
    }

    private fun tryExtinguishByItems(level: ServerLevel, firePos: BlockPos) {
        val x = firePos.x
        val y = firePos.y
        val z = firePos.z
        val box = AABB(x - 0.125, y.toDouble(), z - 0.125, x + 1.125, y + 1.0, z + 1.125)
        var count = 0
        for (itemEntity in level.getEntitiesOfClass(ItemEntity::class.java, box)) {
            val s = itemEntity.item
            if (!s.isEmpty && isRawFood(s.item)) count += s.count
        }
        if (count < 2) return
        if (count > 15 || level.random.nextFloat() < 0.01f * 2.0.pow(count.toDouble())) {
            level.setBlock(firePos, Blocks.AIR.defaultBlockState(), 3)
        }
    }
}
