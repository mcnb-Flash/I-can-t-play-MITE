package name.icpm.block

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState

/**
 * ICPM 传送门框架验证工具（Forge 1.20.1 移植）。
 *
 * 类似原版 PortalShape，用于检查传送门结构是否完整（黑曜石框架）。
 * 当黑曜石框架被破坏时，传送门方块应自动消失（见各 portal block 的 [net.minecraft.world.level.block.Block.updateShape]）。
 */
class ICPMPortalShape(
    private val level: BlockGetter,
    origin: BlockPos,
    private val axis: Direction.Axis
) {
    private val MAX_WIDTH = 21
    private val MAX_HEIGHT = 21
    private val MIN_WIDTH = 2
    private val MIN_HEIGHT = 3
    // 1.20.1 BlockGetter 无 getMinBuildHeight；用足够低的下界常量替代（覆盖所有维度下限）
    private val MIN_Y = -2032

    internal var width = 0
    internal var height = 0
    internal var bottomLeft: BlockPos? = null

    init {
        scan(origin)
    }

    private fun scan(origin: BlockPos) {
        val rightDir = if (axis == Direction.Axis.X) Direction.WEST else Direction.SOUTH
        val downDir = Direction.DOWN

        val cursor = origin.mutable()
        while (cursor.y > MIN_Y && isPortal(level.getBlockState(cursor.move(downDir)))) {
            // 向下扫描到传送门下方第一个非传送门方块
        }
        val bottomCenter = cursor.above()

        val leftDir = rightDir.opposite
        var leftCount = 0
        cursor.set(bottomCenter)
        while (leftCount <= MAX_WIDTH && isPortal(level.getBlockState(cursor.move(leftDir)))) {
            leftCount++
        }
        val bl = cursor.relative(rightDir)

        var w = 0
        cursor.set(bl)
        while (w <= MAX_WIDTH && isPortal(level.getBlockState(cursor))) {
            w++
            cursor.move(rightDir)
        }

        var h = 0
        cursor.set(bl)
        while (h <= MAX_HEIGHT && isPortal(level.getBlockState(cursor))) {
            h++
            val rightEdge = bl.relative(rightDir, w - 1).above(h - 1)
            if (!isPortal(level.getBlockState(rightEdge))) {
                break
            }
            cursor.move(Direction.UP)
        }

        if (w < MIN_WIDTH || h < MIN_HEIGHT || w > MAX_WIDTH || h > MAX_HEIGHT) {
            width = 0
            height = 0
            bottomLeft = null
            return
        }
        width = w
        height = h
        bottomLeft = bl
    }

    fun isValid(): Boolean {
        val bl = bottomLeft ?: return false
        if (width < MIN_WIDTH || height < MIN_HEIGHT) return false
        val rightDir = if (axis == Direction.Axis.X) Direction.WEST else Direction.SOUTH
        val cursor = BlockPos.MutableBlockPos()

        for (i in 0 until width) {
            cursor.set(bl).move(rightDir, i).move(Direction.DOWN)
            if (!isFrame(level.getBlockState(cursor))) return false
        }
        for (i in 0 until width) {
            cursor.set(bl).move(rightDir, i).move(Direction.UP, height)
            if (!isFrame(level.getBlockState(cursor))) return false
        }
        for (j in 0 until height) {
            cursor.set(bl).move(Direction.UP, j).move(rightDir.opposite)
            if (!isFrame(level.getBlockState(cursor))) return false
        }
        for (j in 0 until height) {
            cursor.set(bl).move(Direction.UP, j).move(rightDir, width)
            if (!isFrame(level.getBlockState(cursor))) return false
        }
        return true
    }

    fun isPortal(pos: BlockPos): Boolean {
        val bl = bottomLeft ?: return false
        val rightDir = if (axis == Direction.Axis.X) Direction.WEST else Direction.SOUTH
        val relX = if (axis == Direction.Axis.X) bl.x - pos.x else bl.z - pos.z
        val relY = pos.y - bl.y
        if (relX < 0 || relX >= width || relY < 0 || relY >= height) return false
        return if (axis == Direction.Axis.X) pos.z == bl.z else pos.x == bl.x
    }

    companion object {
        fun isPortal(state: BlockState): Boolean {
            val block: Block = state.block
            return block is UnderworldPortalBlock || block is ReturnPortalBlock || block is HellPortalBlock
        }

        fun isFrame(state: BlockState): Boolean = state.`is`(Blocks.OBSIDIAN)
    }

    fun getWidth(): Int = width
    fun getHeight(): Int = height
    fun getBottomLeft(): BlockPos? = bottomLeft
    fun getAxis(): Direction.Axis = axis
}
