package name.icpm.block

import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.LevelAccessor
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import name.icpm.common.ICPMPortalHandler

/**
 * 返回传送门方块（任何维度 -> 主世界出生点）。
 */
class ReturnPortalBlock(properties: Properties) : ICPMAbstractPortalBlock(properties) {

    override fun portalType(): ICPMPortalHandler.PortalType = ICPMPortalHandler.PortalType.RETURN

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
