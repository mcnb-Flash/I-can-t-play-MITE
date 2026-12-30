package name.icpm.block

import name.icpm.inventory.ICPMEnchantmentMenu
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraftforge.network.NetworkHooks

/**
 * ICPM 绿宝石附魔台方块（1.6.4 BlockEnchantmentTable, Material.emerald）。
 *
 * 与原版一致：右键打开附魔界面（[ICPMEnchantmentMenu] 继承原版 [net.minecraft.world.inventory.EnchantmentMenu]）。
 * 原版 EnchantmentMenu 以 ContainerLevelAccess 扫描周围书架，不依赖方块实体，故用普通 Block + 打开菜单即可。
 * 缺失的仅是浮动书本的客户端动画（纯视觉，无功能影响）。
 */
class EmeraldEnchantingTableBlock(properties: Properties) : Block(properties) {

    override fun use(state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) {
            val access = ContainerLevelAccess.create(level, pos)
            val title = Component.translatable("container.icpm.emerald_enchantment")
            NetworkHooks.openScreen(player as net.minecraft.server.level.ServerPlayer, object : MenuProvider {
                override fun getDisplayName(): Component = title
                override fun createMenu(id: Int, inv: Inventory, p: Player): AbstractContainerMenu =
                    ICPMEnchantmentMenu(id, inv, access)
            })
        }
        return InteractionResult.SUCCESS
    }

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL
}
