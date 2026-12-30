package name.icpm.common

import name.icpm.network.ICPMNetwork
import name.icpm.network.InventoryCraftSyncPacket
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.TransientCraftingContainer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.crafting.RecipeType
import net.minecraftforge.network.PacketDistributor

/**
 * 背包 2x2 合成栏时间机制 —— 服务端开始/取走逻辑（Forge 1.20.1）。
 *
 * 忠实移植 Fabric `ICPM.startBackpackCraft` / `ICPM.takeBackpackCraft`。
 *
 * **1.20.1 适配点**：
 * - 1.21 无 `RecipeInput`/`RecipeHolder`：改用 `TransientCraftingContainer(menu, 2, 2)`
 *   （其 getItem(i) 直接映射菜单的 slot 1~4，正好是背包 2x2 网格），
 *   `RecipeManager.getRecipeFor(RecipeType, Container, Level)` 在 1.20.1 直接返回 `Optional<T>`；
 * - 配方难度：不用 Fabric 侧的 recipe id 哈希（那不是 R196 行为）。R196
 *   `RecipeHelper.addRecipe:38-58` 是「难度 = Σ组件难度」；1.20.1 没有 recipe.setDifficulty
 *   字段，故在合成时按当前 2x2 网格实时求和，网格即该配方的输入，语义等价；
 * - `ItemStack.isSameItemSameTags`（1.20.1 名，1.20.5+ 才叫 isSameItemSameComponents）。
 */
object ICPMBackpackCraft {

    /** 开始一次背包合成：校验配方 → 记录状态 → 下发进度同步。 */
    fun startBackpackCraft(player: ServerPlayer, invMenu: AbstractContainerMenu) {
        val uuid = player.uuid
        if (ICPMInventoryCraftingState.isActive(uuid)) return

        val resultSlot = invMenu.getSlot(0)
        val result = resultSlot.item
        if (result.isEmpty) return

        // 1.20.1：用 TransientCraftingContainer(menu,2,2) 映射 slot 1~4 作为 2x2 配方输入
        val grid = TransientCraftingContainer(invMenu, 2, 2)
        val level = player.level() as ServerLevel
        val recipe = level.server.recipeManager.getRecipeFor(RecipeType.CRAFTING, grid, level).orElse(null) ?: return
        val recipeResult = recipe.assemble(grid, level.registryAccess())
        if (recipeResult.isEmpty) return

        // 配方难度 = Σ组件难度（R196 RecipeHelper.addRecipe:38-58）。
        // 未收录组件返回 0，与 R196 对「未设难度组件」跳过不计（:53-56）同口径；
        // 下限由 CraftingTimeHelper 钳到 25 tick（R196 EntityPlayerSP:513-521）。
        val components = (0 until grid.containerSize).map { grid.getItem(it) }
        val difficulty = ICPMComponentDifficulty.INSTANCE.sumComponentDifficulty(components)
        val duration = CraftingTimeHelper.INSTANCE.calculateCraftingTime(EnumQuality.AVERAGE, difficulty, 0f)
        val startTick = level.gameTime
        ICPMInventoryCraftingState.start(uuid, startTick, duration.toLong(), recipeResult)
        sync(player, true, duration.toLong(), startTick)
    }

    /**
     * 取走背包合成成品：校验完成度与配方未被改动，消耗网格材料并发放成品。
     */
    fun takeBackpackCraft(player: ServerPlayer, invMenu: AbstractContainerMenu) {
        val uuid = player.uuid
        if (!ICPMInventoryCraftingState.isActive(uuid)) return

        val level = player.level() as ServerLevel
        val currentTick = level.gameTime
        if (!ICPMInventoryCraftingState.isComplete(uuid, currentTick)) return

        val resultSlot = invMenu.getSlot(0)
        val currentResult = resultSlot.item
        val expected = ICPMInventoryCraftingState.getExpectedResult(uuid)
        // 网格被改动则取消本次取走，防止白嫖
        if (currentResult.isEmpty || expected.isEmpty ||
            !ItemStack.isSameItemSameTags(currentResult, expected)
        ) {
            ICPMInventoryCraftingState.clear(uuid)
            sync(player, false, 0L, 0L)
            return
        }

        // 消耗 2x2 网格材料（每格 1 个）
        for (i in 1..4) {
            val s = invMenu.getSlot(i)
            val st = s.item
            if (!st.isEmpty) {
                st.shrink(1)
                s.set(st)
            }
        }

        // 发放成品到玩家背包
        val toGive = currentResult.copy()
        if (!player.inventory.add(toGive)) {
            player.drop(toGive, false)
        }

        // 清空结果槽
        resultSlot.set(ItemStack.EMPTY)

        // 重置状态并通知客户端
        ICPMInventoryCraftingState.clear(uuid)
        sync(player, false, 0L, 0L)
    }

    /** 下发进度同步包（S→C）。 */
    fun sync(player: ServerPlayer, active: Boolean, durationTick: Long, startTick: Long) {
        ICPMNetwork.CHANNEL.send(
            PacketDistributor.PLAYER.with { player },
            InventoryCraftSyncPacket(active, durationTick, startTick)
        )
    }
}
