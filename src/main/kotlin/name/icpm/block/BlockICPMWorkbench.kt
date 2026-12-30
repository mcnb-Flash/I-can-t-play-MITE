package name.icpm.block

import name.icpm.inventory.ICPMWorkbenchMenu
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import net.minecraftforge.network.NetworkHooks

/**
 * ICPM 工作台方块（Forge 1.20.1，品质 / 时序 / 等级门控版）。
 *
 * 打开独立菜单 [ICPMWorkbenchMenu]（MenuType = [name.icpm.ICPMMenus.WORKBENCH_MENU]），
 * 经网络缓冲传递方块坐标供客户端重建；3×3 合成的结果槽门控、品质切换、合成周期与经验花费
 * 由 [name.icpm.common.ICPMWorkbenchCraft] 与 [name.icpm.mixin.ICPMWorkbenchCraftingForgeMixin] 实现。
 */
open class BlockICPMWorkbench(
    val tier: Int,
    val displayName: String,
    properties: Properties
) : Block(properties) {

    companion object {
        val SHAPE: VoxelShape = Block.box(0.0, 0.0, 0.0, 16.0, 12.0, 16.0)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = SHAPE

    override fun use(state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) {
            val title = menuTitle(state)
            NetworkHooks.openScreen(player as net.minecraft.server.level.ServerPlayer, object : MenuProvider {
                override fun getDisplayName(): Component = Component.literal(title)
                override fun createMenu(id: Int, inv: Inventory, p: Player): AbstractContainerMenu =
                    ICPMWorkbenchMenu(id, inv, pos, tier)
            }) { buf -> buf.writeBlockPos(pos) }
        }
        return InteractionResult.SUCCESS
    }

    /** 容器标题（燧石工作台按木材变化，基类固定） */
    open fun menuTitle(state: BlockState): String = displayName

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL
}
