package name.icpm.common

import name.icpm.ICPM
import name.icpm.ICPMBlocks
import name.icpm.block.HellPortalBlock
import name.icpm.block.ICPMSparkBlock
import name.icpm.block.ICPMAbstractPortalBlock
import name.icpm.block.ReturnPortalBlock
import name.icpm.block.UnderworldPortalBlock
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.FlintAndSteelItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.CampfireBlock
import net.minecraft.world.level.block.CandleBlock
import net.minecraft.world.level.block.CandleCakeBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.entity.player.Player
import net.minecraft.server.level.ServerLevel
import net.minecraftforge.event.entity.player.PlayerInteractEvent
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod

/**
 * ICPM 传送门事件处理（Forge 1.20.1，替代 Fabric 的 FlintAndSteelMixin / ICPMPortalTriggerMixin）。
 *
 * - 传送触发改由 [name.icpm.block.ICPMAbstractPortalBlock.entityInside] 在实体处于传送门方块内时调用
 *   [ICPMPortalHandler.teleport]（1.20.1 无原版 Portal.setAsInsidePortal，亦无 EntityTickEvent）。
 * - [onRightClickBlock]：手持打火石右键黑曜石框架 → 生成 ICPM 传送门；右键非黑曜石 → 放置火花（R196）。
 */
@Mod.EventBusSubscriber(modid = ICPM.MOD_ID)
object ICPMPortalEventHandler {

    @SubscribeEvent
    fun onRightClickBlock(event: PlayerInteractEvent.RightClickBlock) {
        val player = event.entity
        val level = event.level
        if (level.isClientSide) return
        val stack = event.itemStack
        if (stack.item !is FlintAndSteelItem) return

        val pos = event.pos
        val face = event.face ?: return
        val clickedState = level.getBlockState(pos)

        if (clickedState.`is`(Blocks.OBSIDIAN)) {
            val seed = pos.relative(face)
            val frame = findPortalFrame(level as ServerLevel, pos, seed) ?: return
            val portalBlock = determinePortalBlock(level, frame) ?: return
            fillPortal(level, frame, portalBlock)
            level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0f, 1.0f)
            stack.hurtAndBreak(1, player) { }
            event.isCanceled = true
            event.cancellationResult = InteractionResult.SUCCESS
            return
        }

        // 营火 / 蜡烛（1.6.4 不存在）→ 交回原版打火石逻辑
        if (clickedState.block is CampfireBlock || clickedState.block is CandleBlock || clickedState.block is CandleCakeBlock) {
            return
        }

        // R196：邻居空气格 → 放置火花
        val sparkPos = pos.relative(face)
        if (!level.getBlockState(sparkPos).isAir) return
        if (!(level.mayInteract(player, sparkPos) && player.mayUseItemAt(sparkPos, face, stack))) return

        level.setBlock(sparkPos, ICPMBlocks.SPARK.get().defaultBlockState(), 11)
        level.playSound(
            null, sparkPos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0f,
            level.random.nextFloat() * 0.4f + 0.8f
        )
        stack.hurtAndBreak(1, player) { }
        event.isCanceled = true
        event.cancellationResult = InteractionResult.SUCCESS
    }

    // ===================== 框架检测（ported from FlintAndSteelMixin） =====================

    private const val MAX_WIDTH = 21
    private const val MIN_WIDTH = 2
    private const val MIN_HEIGHT = 3
    private const val MAX_HEIGHT = 21

    private data class PortalFrame(
        val axis: Direction.Axis,
        val rightDir: Direction,
        val minPos: BlockPos,
        val width: Int,
        val height: Int
    )

    private fun isEmpty(s: BlockState): Boolean {
        return s.isAir || s.`is`(net.minecraft.tags.BlockTags.FIRE)
            || s.block is UnderworldPortalBlock || s.block is ReturnPortalBlock
            || s.block is HellPortalBlock || s.`is`(Blocks.NETHER_PORTAL)
    }

    private fun isFrame(s: BlockState): Boolean = s.`is`(Blocks.OBSIDIAN)

    private fun distanceUntilEdge(level: ServerLevel, pos: BlockPos, dir: Direction): Int {
        val m = pos.mutable()
        for (i in 0..MAX_WIDTH) {
            if (!isEmpty(level.getBlockState(m))) {
                val below = level.getBlockState(m.move(Direction.DOWN))
                if (!isFrame(below)) break
            }
            val s = level.getBlockState(m)
            if (!isEmpty(s)) {
                return if (isFrame(s)) i else 0
            }
        }
        return 0
    }

    private fun calculateBottomLeft(level: ServerLevel, pos: BlockPos, rightDir: Direction): BlockPos? {
        val i = maxOf(level.minBuildHeight, pos.y - 21)
        var p = pos
        while (p.y > i && isEmpty(level.getBlockState(p.below()))) {
            p = p.below()
        }
        val opposite = rightDir.opposite
        val j = distanceUntilEdge(level, p, opposite) - 1
        if (j < 0) return null
        return p.relative(opposite, j)
    }

    private fun calculateWidth(level: ServerLevel, bottomLeft: BlockPos, rightDir: Direction): Int {
        val i = distanceUntilEdge(level, bottomLeft, rightDir)
        return if (i in MIN_WIDTH..MAX_WIDTH) i else 0
    }

    private fun hasTopFrame(level: ServerLevel, bottomLeft: BlockPos, rightDir: Direction, width: Int, height: Int): Boolean {
        val m = BlockPos.MutableBlockPos()
        for (k in 0 until width) {
            m.set(bottomLeft).move(Direction.UP, height).move(rightDir, k)
            if (!isFrame(level.getBlockState(m))) return false
        }
        return true
    }

    private fun calculateHeight(level: ServerLevel, bottomLeft: BlockPos, rightDir: Direction, width: Int): Int {
        val m = BlockPos.MutableBlockPos()
        for (j in 0 until MAX_HEIGHT) {
            m.set(bottomLeft).move(Direction.UP, j).move(rightDir, -1)
            if (!isFrame(level.getBlockState(m))) return j
            m.set(bottomLeft).move(Direction.UP, j).move(rightDir, width)
            if (!isFrame(level.getBlockState(m))) return j
            for (k in 0 until width) {
                val ip = bottomLeft.relative(Direction.UP, j).relative(rightDir, k)
                if (!isEmpty(level.getBlockState(ip))) return j
            }
        }
        return MAX_HEIGHT
    }

    private fun findShapeAt(level: ServerLevel, seed: BlockPos, axis: Direction.Axis): PortalFrame? {
        val rightDir = if (axis == Direction.Axis.X) Direction.WEST else Direction.SOUTH
        val bottomLeft = calculateBottomLeft(level, seed, rightDir) ?: return null
        val width = calculateWidth(level, bottomLeft, rightDir)
        if (width == 0) return null
        val height = calculateHeight(level, bottomLeft, rightDir, width)
        if (height < MIN_HEIGHT || height > MAX_HEIGHT) return null
        if (!hasTopFrame(level, bottomLeft, rightDir, width, height)) return null
        return PortalFrame(axis, rightDir, bottomLeft, width, height)
    }

    private fun seedTouchesFrame(frame: PortalFrame, seed: BlockPos, clickedObsidian: BlockPos): Boolean {
        val corner = frame.minPos.relative(frame.rightDir, frame.width - 1).relative(Direction.UP, frame.height - 1)
        val minX = minOf(frame.minPos.x, corner.x)
        val maxX = maxOf(frame.minPos.x, corner.x)
        val minY = minOf(frame.minPos.y, corner.y)
        val maxY = maxOf(frame.minPos.y, corner.y)
        val minZ = minOf(frame.minPos.z, corner.z)
        val maxZ = maxOf(frame.minPos.z, corner.z)
        if (seed.x < minX || seed.x > maxX) return false
        if (seed.y < minY || seed.y > maxY) return false
        if (seed.z < minZ || seed.z > maxZ) return false
        if (clickedObsidian.x < minX - 1 || clickedObsidian.x > maxX + 1) return false
        if (clickedObsidian.y < minY - 1 || clickedObsidian.y > maxY + 1) return false
        if (clickedObsidian.z < minZ - 1 || clickedObsidian.z > maxZ + 1) return false
        return true
    }

    private fun findPortalFrame(level: ServerLevel, clickedObsidian: BlockPos, primarySeed: BlockPos): PortalFrame? {
        for (axis in arrayOf(Direction.Axis.X, Direction.Axis.Z)) {
            val f = findShapeAt(level, primarySeed, axis)
            if (f != null && seedTouchesFrame(f, primarySeed, clickedObsidian)) return f
        }
        for (dir in Direction.values()) {
            val candidate = clickedObsidian.relative(dir)
            if (!isEmpty(level.getBlockState(candidate))) continue
            for (axis in arrayOf(Direction.Axis.X, Direction.Axis.Z)) {
                val f = findShapeAt(level, candidate, axis)
                if (f != null && seedTouchesFrame(f, candidate, clickedObsidian)) return f
            }
        }
        return null
    }

    private fun determinePortalBlock(level: ServerLevel, frame: PortalFrame): Block? {
        val dim = level.dimension()
        val bottomY = frame.minPos.y
        if (dim == Level.OVERWORLD) {
            return if (bottomY < -55) ICPMBlocks.UNDERWORLD_PORTAL.get() else ICPMBlocks.RETURN_PORTAL.get()
        } else if (dim == ICPMPortalHandler.UNDERWORLD_KEY) {
            if (isOnMantle(level, frame) && bottomY < -55) return ICPMBlocks.HELL_PORTAL.get()
            return ICPMBlocks.UNDERWORLD_PORTAL.get()
        } else if (dim == Level.NETHER) {
            return ICPMBlocks.HELL_PORTAL.get()
        }
        return null
    }

    private fun isOnMantle(level: ServerLevel, frame: PortalFrame): Boolean {
        val mantle = ICPMBlocks.MANTLE.get() ?: return false
        val a = frame.minPos.below().below()
        val b = frame.minPos.relative(frame.rightDir, frame.width - 1).below().below()
        val center = frame.minPos.relative(frame.rightDir, frame.width / 2).below().below()
        return level.getBlockState(a).`is`(mantle)
            || level.getBlockState(b).`is`(mantle)
            || level.getBlockState(center).`is`(mantle)
    }

    private fun fillPortal(level: ServerLevel, frame: PortalFrame, portalBlock: Block) {
        var portalState = portalBlock.defaultBlockState().setValue(ICPMAbstractPortalBlock.AXIS, frame.axis)
        val corner = frame.minPos.relative(Direction.UP, frame.height - 1).relative(frame.rightDir, frame.width - 1)
        for (pos in BlockPos.betweenClosed(frame.minPos, corner)) {
            level.setBlockAndUpdate(pos, portalState)
        }
    }
}
