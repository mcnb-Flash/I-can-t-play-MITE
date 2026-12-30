package name.icpm.inventory

import name.icpm.ICPMBlocks
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.EnchantmentMenu

/**
 * 绿宝石附魔台专用菜单。
 *
 * 直接继承原版 [EnchantmentMenu] 复用全部附魔逻辑（消耗青金石/经验、读取周围书架加成、附魔等级计算）。
 * 必须 override [stillValid]：原版 EnchantmentMenu.stillValid 校验所处方块是否为
 * [net.minecraft.world.level.block.Blocks.ENCHANTING_TABLE]；本方块为普通 Block 子类，不 override 会导致
 * 菜单一打开立即被服务端关闭。这里改为校验我们注册的绿宝石附魔台方块实例。
 */
class ICPMEnchantmentMenu(
    containerId: Int,
    inventory: Inventory,
    private val access: ContainerLevelAccess
) : EnchantmentMenu(containerId, inventory, access) {

    override fun stillValid(player: Player): Boolean {
        val block = ICPMBlocks.EMERALD_ENCHANTING_TABLE.get()
        return AbstractContainerMenu.stillValid(access, player, block)
    }
}
