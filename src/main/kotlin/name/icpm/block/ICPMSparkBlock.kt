package name.icpm.block

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.LevelReader
import net.minecraft.world.level.block.BaseFireBlock
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.FireBlock
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState

/**
 * R196 [BlockSpark]（火花）忠实移植（Forge 1.20.1 适配）。
 *
 * 1.21.1 原版 FireBlock 用 MapCodec/codec() 注册——该 API 在 1.20.1 不存在，此处不重写 codec，
 * 直接继承 FireBlock。火花本身是纯中间态：放置后 2 tick 判定「邻格可燃/下方地狱岩 → 变火，否则消失」，
 * 不蔓延、不受降雨影响、不参与随机刻（覆盖 super 行为）。
 */
class ICPMSparkBlock(properties: Properties) : FireBlock(properties) {

    /** R196 scheduleBlockUpdate(..., 2)：火花存活 2 tick。 */
    companion object {
        const val SPARK_TICKS = 2
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (canNeighborBurn(level, pos) || level.getBlockState(pos.below()).`is`(Blocks.NETHERRACK)) {
            val fire = BaseFireBlock.getState(level, pos)
            level.setBlock(pos, if (fire.isAir) Blocks.FIRE.defaultBlockState() else fire, 3)
        } else {
            level.removeBlock(pos, false)
        }
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        if (!level.isClientSide) {
            level.scheduleTick(pos, this, SPARK_TICKS)
        }
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = defaultBlockState()

    override fun updateShape(
        state: BlockState,
        direction: Direction,
        neighborState: BlockState,
        level: LevelAccessor,
        pos: BlockPos,
        neighborPos: BlockPos
    ): BlockState = state

    override fun canSurvive(state: BlockState, level: LevelReader, pos: BlockPos): Boolean = true

    override fun isRandomlyTicking(state: BlockState): Boolean = false

    /**
     * R196 canNeighborBurn：六向邻格任一「可被点燃」即真。
     * 现代等价公开入口为 [FireBlock.canBurn]（同一张可燃/助燃表）。
     */
    fun canNeighborBurn(level: BlockGetter, pos: BlockPos): Boolean {
        for (direction in Direction.values()) {
            if (canBurn(level.getBlockState(pos.relative(direction)))) return true
        }
        return false
    }
}
