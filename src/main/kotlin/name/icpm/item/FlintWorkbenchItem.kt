package name.icpm.item

import name.icpm.block.BlockICPMFlintWorkbench
import net.minecraft.network.chat.Component
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState

/**
 * 燧石工作台物品（多原木衍生变体；Forge 1.20.1 NBT 适配）。
 *
 * Fabric 端木材变体走原版 {@code minecraft:block_state} 数据组件；1.20.1 无 DataComponents，
 * 改用物品栈 NBT 的 [WOOD_TAG] 键存储 wood 索引（0..10），放置时应用到方块 [BlockICPMFlintWorkbench.WOOD]。
 */
class FlintWorkbenchItem(block: Block, properties: Properties) : BlockItem(block, properties) {

    companion object {
        /** 木材变体在物品栈 NBT 中的键（对应 Fabric 的 BLOCK_STATE 组件里的 "wood"）。 */
        const val WOOD_TAG = "icpm_flint_workbench_wood"

        /** 读取物品栈的木材变体；缺失或非法时回退为 0（橡木） */
        fun getWood(stack: ItemStack): Int {
            val tag = stack.tag ?: return 0
            return tag.getInt(WOOD_TAG) and 15
        }

        /** 创建指定木材的燧石工作台物品栈 */
        fun createStack(block: Block, wood: Int): ItemStack {
            val stack = ItemStack(block)
            stack.orCreateTag.putInt(WOOD_TAG, wood and 15)
            return stack
        }
    }

    override fun getPlacementState(context: BlockPlaceContext): BlockState? {
        val state = super.getPlacementState(context) ?: return null
        val wood = getWood(context.getItemInHand())
        return if (wood in 0..10) state.setValue(BlockICPMFlintWorkbench.WOOD, wood) else state
    }

    override fun getName(stack: ItemStack): Component {
        return Component.literal(BlockICPMFlintWorkbench.woodName(getWood(stack)) + "燧石工作台")
    }
}
