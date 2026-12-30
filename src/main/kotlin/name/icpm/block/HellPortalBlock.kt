package name.icpm.block

import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.LevelAccessor
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import name.icpm.common.ICPMPortalHandler

/**
 * 地狱传送门方块（地下世界 <-> 地狱）。
 */
class HellPortalBlock(properties: Properties) : ICPMAbstractPortalBlock(properties) {

    override fun portalType(): ICPMPortalHandler.PortalType = ICPMPortalHandler.PortalType.HELL

    override fun updateShape(
        state: BlockState,
        direction: Direction,
        neighborState: BlockState,
        level: LevelAccessor,
        pos: BlockPos,
        neighborPos: BlockPos
    ): BlockState {
        val axis1 = state.getValue(ICPMAbstractPortalBlock.AXIS)
        val axis = direction.axis
        if (axis1 != axis && axis.isHorizontal) {
            return super.updateShape(state, direction, neighborState, level, pos, neighborPos)
        }
        if (!ICPMPortalShape.isPortal(neighborState) && !ICPMPortalShape(level, pos, axis1).isValid()) {
            return Blocks.AIR.defaultBlockState()
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos)
    }
}
