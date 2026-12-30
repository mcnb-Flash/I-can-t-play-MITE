package name.icpm.block

import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.IntegerProperty

/**
 * 燧石工作台（1.20.1 简化版）。
 *
 * 仅保留 `wood` 状态属性（0..10，对应不同原木的衍生外观），功能同 [BlockICPMWorkbench]（tier=0，原版 3×3）。
 * 完整多原木外观模型 / 物品端 block_state 组件闭环留待资源与高级特性批次补齐。
 */
class BlockICPMFlintWorkbench(properties: Properties) :
    BlockICPMWorkbench(0, "燧石工作台", properties) {

    companion object {
        /** 木材衍生类型；ordinal 即 `wood` 状态值 */
        @JvmField
        val WOOD: IntegerProperty = IntegerProperty.create("wood", 0, 10)

        /** wood 索引 → 原木显示名（0=橡木 … 10=诡异木）；物品名与菜单标题共用，避免重复映射。 */
        fun woodName(wood: Int): String = when (wood) {
            0 -> "橡木"; 1 -> "云杉木"; 2 -> "白桦木"; 3 -> "丛林木"; 4 -> "金合欢木"
            5 -> "深色橡木"; 6 -> "红树木"; 7 -> "樱木"; 8 -> "竹"; 9 -> "绯红木"; 10 -> "诡异木"
            else -> "橡木"
        }
    }

    init {
        registerDefaultState(stateDefinition.any().setValue(WOOD, 0))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(WOOD)
    }

    override fun menuTitle(state: BlockState): String {
        return woodName(state.getValue(WOOD)) + "燧石工作台"
    }
}
