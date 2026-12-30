package name.icpm.inventory

import name.icpm.block.BlockICPMFlintWorkbench
import name.icpm.block.BlockICPMWorkbench
import net.minecraft.core.BlockPos
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.CraftingMenu
import net.minecraft.world.inventory.ContainerLevelAccess

/**
 * ICPM 工作台菜单（Forge 1.20.1，品质 / 时序 / 等级门控版）。
 *
 * 继承原版 [CraftingMenu] 复用 3×3 网格、配方书与快捷移动；差异：
 *  - 使用独立 MenuType [name.icpm.ICPMMenus.WORKBENCH_MENU]，客户端与服务端均构造本类
 *    （原版 MenuType.CRAFTING 在客户端会构造普通 CraftingMenu，无法识别门控）；
 *  - 携带方块坐标 [pos] 与工作台等级 [tier]（R196 getBenchAndToolsModifier 速度修正）；
 *  - 结果槽（slot 0）的即时取走由 [name.icpm.mixin.ICPMWorkbenchCraftingForgeMixin] 服务端拦截，
 *    按 [name.icpm.common.ICPMWorkbenchCraft] 计算周期、品质与经验花费后延迟发放。
 */
class ICPMWorkbenchMenu(
    containerId: Int,
    inventory: Inventory,
    val pos: BlockPos,
    val tier: Int
) : CraftingMenu(containerId, inventory, ContainerLevelAccess.create(inventory.player.level(), pos)) {

    companion object {
        /** IForgeMenuType 客户端工厂：从网络缓冲读取方块坐标并重建菜单 */
        fun create(syncId: Int, inv: Inventory, buf: FriendlyByteBuf): ICPMWorkbenchMenu {
            val pos = buf.readBlockPos()
            val block = inv.player.level().getBlockState(pos).block
            val tier = (block as? BlockICPMWorkbench)?.tier ?: 0
            return ICPMWorkbenchMenu(syncId, inv, pos, tier)
        }
    }

    override fun getType() = name.icpm.ICPMMenus.WORKBENCH_MENU.get()

    override fun stillValid(player: Player): Boolean {
        val b = player.level().getBlockState(pos).block
        return b is BlockICPMWorkbench || b is BlockICPMFlintWorkbench
    }
}
