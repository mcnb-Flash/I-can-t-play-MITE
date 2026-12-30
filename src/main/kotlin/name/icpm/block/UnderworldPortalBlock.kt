package name.icpm.block

import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.LevelAccessor
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import name.icpm.common.ICPMPortalHandler

/**
 * 地下世界传送门方块（主世界 <-> 地下世界）。
 */
class UnderworldPortalBlock(properties: Properties) : ICPMAbstractPortalBlock(properties) {

    override fun portalType(): ICPMPortalHandler.PortalType = ICPMPortalHandler.PortalType.UNDERWORLD

    /**
     * 框架被破坏时，传送门方块随框架失效而消失（复用 ICPMPortalShape 校验）。
     */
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
