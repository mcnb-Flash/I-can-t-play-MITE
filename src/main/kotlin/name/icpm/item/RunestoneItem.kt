package name.icpm.item

import name.icpm.block.BlockRunestone
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState

/**
 * 符文石物品（R196 ItemRunestone 忠实移植；Forge 1.20.1 NBT 适配）。
 *
 * - 放置时按物品栈的符文变体设定方块 [BlockRunestone.VARIANT]（默认 0 / Nul）。
 * - 显示名追加魔法名："秘银符文石 \"Quas\""（R196 ItemRunestone.getItemDisplayName）。
 * - 手持右键空中循环变体（选好后再放置，符文门 4 角即带上对应变体编码 seed）。
 *
 * 说明：Fabric 端符文变体走 [name.icpm.ICPM.RUNESTONE_VARIANT] 数据组件；1.20.1 无 Mojang
 * DataComponents 体系，改用物品栈 NBT 的 [VARIANT_TAG] 键存储（见 Forge 既定 NBT-shim 策略）。
 */
class RunestoneItem(block: Block, properties: Properties) : BlockItem(block, properties) {

    companion object {
        /** 符文变体在物品栈 NBT 中的键（对应 Fabric 的 RUNESTONE_VARIANT 组件）。 */
        const val VARIANT_TAG = "icpm_runestone_variant"

        /** 从物品栈读取符文变体（默认 0 / Nul） */
        fun getVariant(stack: ItemStack): Int {
            val tag = stack.tag ?: return 0
            return tag.getInt(VARIANT_TAG) and 15
        }

        /** 创建指定变体的符文石物品栈 */
        fun createStack(block: Block, variant: Int): ItemStack {
            val stack = ItemStack(block)
            stack.orCreateTag.putInt(VARIANT_TAG, variant and 15)
            return stack
        }
    }

    override fun getPlacementState(context: BlockPlaceContext): BlockState? {
        val state = super.getPlacementState(context) ?: return null
        val variant = getVariant(context.getItemInHand())
        return state.setValue(BlockRunestone.VARIANT, variant)
    }

    override fun getName(stack: ItemStack): Component {
        return Component.literal(
            super.getName(stack).string + " \"" + BlockRunestone.getMagicName(getVariant(stack)) + "\""
        )
    }

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        if (level.isClientSide) {
            return InteractionResultHolder.pass(stack)
        }
        val next = (getVariant(stack) + 1) and 15
        stack.orCreateTag.putInt(VARIANT_TAG, next)
        if (player is ServerPlayer) {
            player.displayClientMessage(Component.literal("符文石变体 → " + BlockRunestone.getMagicName(next)), true)
        }
        return InteractionResultHolder.success(stack)
    }
}
