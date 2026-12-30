package name.icpm.inventory

import name.icpm.ICPMItems
import name.icpm.ICPMMenus
import name.icpm.block.BlockMetalAnvil
import name.icpm.blockentity.TileEntityMetalAnvil
import net.minecraft.core.BlockPos
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.world.Container
import net.minecraft.world.SimpleContainer
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.inventory.DataSlot
import net.minecraft.world.inventory.Slot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * 金属砧容器菜单（Forge 1.20.1 移植）。
 *
 * 槽位：0=输入（待修复工具/护甲/弓/鱼竿），1=材料（金属粒），2=结果。
 * 核心功能：金属粒修复 + 命名。附魔书融合 / 砸书到装备 / 去咒药水 等特性依赖
 * 1.20.1 缺失的 DataComponents 体系，推迟到后续阶段接入（本端先用基础修复+命名）。
 */
class MetalAnvilMenu(
    syncId: Int,
    private val playerInventory: Inventory,
    private val levelAccess: ContainerLevelAccess,
    private val anvilEntity: TileEntityMetalAnvil?,
    private val anvilPos: BlockPos,
    private val fallbackMetalType: BlockMetalAnvil.MetalType = BlockMetalAnvil.MetalType.IRON
) : AbstractContainerMenu(ICPMMenus.METAL_ANVIL_MENU.get(), syncId) {

    companion object {
        @JvmStatic
        fun create(syncId: Int, playerInventory: Inventory, buf: FriendlyByteBuf): MetalAnvilMenu {
            val pos = buf.readBlockPos()
            val level = playerInventory.player.level()
            val blockEntity = level.getBlockEntity(pos) as? TileEntityMetalAnvil
            return MetalAnvilMenu(syncId, playerInventory, ContainerLevelAccess.create(level, pos), blockEntity, pos)
        }
    }

    private val input = SimpleContainer(3)
    private val resultSlotIndex = 2

    private val repairAmountData = DataSlot.standalone()
    private var repairAmount = 0
    private var stackSizeToBeUsedInRepair = 0
    private var repairedItemName: String = ""

    private var clientAnvilDamage = -1
    private var clientAnvilMaxDurability = -1

    init {
        addSlot(object : Slot(input, resultSlotIndex, 134, 47) {
            override fun mayPlace(stack: ItemStack): Boolean = false
            override fun onTake(player: Player, stack: ItemStack) {
                super.onTake(player, stack)
                onResultTaken(player)
            }
        })
        addSlot(object : Slot(input, 0, 27, 47) {
            override fun mayPlace(stack: ItemStack): Boolean = stack.isDamageableItem
            override fun set(stack: ItemStack) {
                super.set(stack)
                updateRepairResult()
            }
        })
        addSlot(object : Slot(input, 1, 76, 47) {
            override fun mayPlace(stack: ItemStack): Boolean = isRepairMaterial(stack)
            override fun set(stack: ItemStack) {
                super.set(stack)
                updateRepairResult()
            }
        })
        for (row in 0 until 3) {
            for (col in 0 until 9) {
                addSlot(Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18))
            }
        }
        for (col in 0 until 9) {
            addSlot(Slot(playerInventory, col, 8 + col * 18, 142))
        }
        addDataSlot(object : DataSlot() {
            override fun get(): Int = anvilEntity?.damage ?: -1
            override fun set(value: Int) { clientAnvilDamage = value }
        })
        addDataSlot(object : DataSlot() {
            override fun get(): Int = (anvilEntity?.blockState?.block as? BlockMetalAnvil)?.maxDurability ?: -1
            override fun set(value: Int) { clientAnvilMaxDurability = value }
        })
    }

    override fun stillValid(player: Player): Boolean {
        val be = anvilEntity ?: return true
        val level = be.level ?: return true
        val pos = anvilPos
        val block = level.getBlockState(pos).block
        return (block is BlockMetalAnvil || block is net.minecraft.world.level.block.AnvilBlock) &&
                player.distanceToSqr(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5) <= 64.0
    }

    override fun quickMoveStack(player: Player, slotIndex: Int): ItemStack {
        val slot = slots[slotIndex]
        if (!slot.hasItem()) return ItemStack.EMPTY
        val itemStack = slot.item
        val originalStack = itemStack.copy()
        return when {
            slotIndex == 2 -> {
                if (!moveItemStackTo(itemStack, 3, 39, true)) return ItemStack.EMPTY
                slot.onQuickCraft(itemStack, originalStack)
                if (itemStack.isEmpty) slot.setByPlayer(ItemStack.EMPTY) else slot.setChanged()
                onResultTaken(player)
                broadcastChanges()
                ItemStack.EMPTY
            }
            slotIndex in 0..1 -> {
                if (!moveItemStackTo(itemStack, 3, 39, true)) return ItemStack.EMPTY
                originalStack
            }
            isRepairMaterial(itemStack) -> {
                if (!moveItemStackTo(itemStack, 1, 2, false)) return ItemStack.EMPTY
                originalStack
            }
            itemStack.isDamageableItem -> {
                if (!moveItemStackTo(itemStack, 0, 1, false)) return ItemStack.EMPTY
                originalStack
            }
            slotIndex in 3..29 -> {
                if (!moveItemStackTo(itemStack, 30, 39, false)) return ItemStack.EMPTY
                originalStack
            }
            slotIndex in 30..38 -> {
                if (!moveItemStackTo(itemStack, 3, 30, false)) return ItemStack.EMPTY
                originalStack
            }
            else -> ItemStack.EMPTY
        }
    }

    override fun removed(player: Player) {
        super.removed(player)
        levelAccess.execute { _, _ ->
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            clearContainer(player, input)
        }
    }

    private fun isRepairMaterial(stack: ItemStack): Boolean {
        if (stack.isEmpty) return false
        val item = stack.item
        return item == Items.IRON_NUGGET || item == Items.GOLD_NUGGET ||
                item == ICPMItems.COPPER_NUGGET.get() || item == ICPMItems.SILVER_NUGGET.get() ||
                item == ICPMItems.ANCIENT_METAL_NUGGET.get() || item == ICPMItems.MITHRIL_NUGGET.get() ||
                item == ICPMItems.ADAMANTIUM_NUGGET.get() || item == ICPMItems.NETHERITE_NUGGET.get()
    }

    private fun updateRepairResult() {
        val inputStack = input.getItem(0)
        val materialStack = input.getItem(1)
        if (inputStack.isEmpty) {
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }
        if (materialStack.isEmpty) {
            handlePureRename(inputStack)
            return
        }
        if (!inputStack.isDamageableItem || inputStack.damageValue <= 0) {
            if (inputStack.isDamageableItem && inputStack.damageValue <= 0) {
                playerInventory.player.displayClientMessage(Component.literal("工具耐久已满，无需修复"), true)
            }
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            return
        }
        val anvilMetal = anvilEntity?.metalType ?: fallbackMetalType
        val toolMaterial = getToolMaterial(inputStack)
        if (toolMaterial == null) {
            playerInventory.player.displayClientMessage(Component.literal("无法识别的工具材质"), true)
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }
        if (anvilMetal.level < toolMaterial.level) {
            playerInventory.player.displayClientMessage(
                Component.literal("砧等级不足：${toolMaterial.id} 工具需要更高等级的砧（当前 ${anvilMetal.id}）"), true
            )
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }
        val nuggetMaterial = getNuggetMetal(materialStack)
        if (nuggetMaterial == null) {
            playerInventory.player.displayClientMessage(Component.literal("材料槽不是可用的金属粒"), true)
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }
        if (toolMaterial != nuggetMaterial) {
            playerInventory.player.displayClientMessage(
                Component.literal("金属粒与工具材质不匹配（需要 ${toolMaterial.id} 粒）"), true
            )
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }

        val id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(inputStack.item)
        if (id == null) {
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }
        val path = id.path
        val maxDamage = inputStack.maxDamage
        val damage = inputStack.damageValue
        val chain = isChainMail(path)
        val repairCost = getRepairCost(path)
        if (repairCost <= 0 || maxDamage <= 0) {
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }
        var unit = if (chain) minOf(damage, maxDamage * 2 / repairCost) else minOf(damage, maxDamage / repairCost)
        if (unit <= 0) {
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
            repairAmount = 0
            stackSizeToBeUsedInRepair = 0
            return
        }
        val initial = unit
        var consumed = 0
        var remaining = damage
        while (unit > 0 && unit == initial && consumed < materialStack.count) {
            remaining -= unit
            unit = if (chain) minOf(remaining, maxDamage * 2 / repairCost) else minOf(remaining, maxDamage / repairCost)
            consumed++
        }
        stackSizeToBeUsedInRepair = consumed
        val newDamage = maxOf(0, damage - initial * consumed)
        val resultStack = inputStack.copy()
        resultStack.count = 1
        resultStack.damageValue = newDamage
        applyNameToResult(resultStack, inputStack)
        input.setItem(resultSlotIndex, resultStack)
        repairAmount = initial
    }

    private fun handlePureRename(inputStack: ItemStack) {
        val inputHasCustomName = inputStack.hasCustomHoverName()
        val displayName = inputStack.hoverName.string
        val isRenaming = !((repairedItemName.isBlank() && !inputHasCustomName) || repairedItemName == displayName)
        if (isRenaming) {
            val named = inputStack.copy()
            named.count = 1
            applyNameToResult(named, inputStack)
            input.setItem(resultSlotIndex, named)
        } else {
            input.setItem(resultSlotIndex, ItemStack.EMPTY)
        }
        repairAmount = 0
        stackSizeToBeUsedInRepair = 0
    }

    private fun applyNameToResult(resultStack: ItemStack, inputStack: ItemStack) {
        if (repairedItemName.isBlank()) {
            if (inputStack.hasCustomHoverName()) resultStack.resetHoverName()
        } else if (repairedItemName != inputStack.hoverName.string) {
            resultStack.setHoverName(Component.literal(repairedItemName))
        }
    }

    private fun getToolMaterial(stack: ItemStack): BlockMetalAnvil.MetalType? {
        if (stack.isEmpty || !stack.isDamageableItem) return null
        val id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.item) ?: return null
        val p = id.path
        return when {
            p.startsWith("copper_") -> BlockMetalAnvil.MetalType.COPPER
            p.startsWith("silver_") -> BlockMetalAnvil.MetalType.SILVER
            p.startsWith("iron_") -> BlockMetalAnvil.MetalType.IRON
            p.startsWith("gold_") || p.startsWith("golden_") -> BlockMetalAnvil.MetalType.GOLD
            p.startsWith("ancient_metal_") -> BlockMetalAnvil.MetalType.ANCIENT_METAL
            p.startsWith("mithril_") -> BlockMetalAnvil.MetalType.MITHRIL
            p.startsWith("adamantium_") -> BlockMetalAnvil.MetalType.ADAMANTIUM
            p.startsWith("netherite_") -> BlockMetalAnvil.MetalType.NETHERITE
            else -> null
        }
    }

    private fun getNuggetMetal(stack: ItemStack): BlockMetalAnvil.MetalType? {
        val item = stack.item
        return when {
            item == ICPMItems.SILVER_NUGGET.get() -> BlockMetalAnvil.MetalType.SILVER
            item == Items.IRON_NUGGET -> BlockMetalAnvil.MetalType.IRON
            item == Items.GOLD_NUGGET -> BlockMetalAnvil.MetalType.GOLD
            item == ICPMItems.COPPER_NUGGET.get() -> BlockMetalAnvil.MetalType.COPPER
            item == ICPMItems.ANCIENT_METAL_NUGGET.get() -> BlockMetalAnvil.MetalType.ANCIENT_METAL
            item == ICPMItems.MITHRIL_NUGGET.get() -> BlockMetalAnvil.MetalType.MITHRIL
            item == ICPMItems.ADAMANTIUM_NUGGET.get() -> BlockMetalAnvil.MetalType.ADAMANTIUM
            item == ICPMItems.NETHERITE_NUGGET.get() -> BlockMetalAnvil.MetalType.NETHERITE
            else -> null
        }
    }

    private fun getRepairCost(path: String): Int {
        if (isChainMail(path)) {
            return when {
                path.contains("helmet") -> 5
                path.contains("chestplate") -> 8
                path.contains("leggings") -> 7
                path.contains("boots") -> 4
                else -> 5
            }
        }
        return when {
            path.contains("helmet") -> 10
            path.contains("chestplate") -> 16
            path.contains("leggings") -> 14
            path.contains("boots") -> 8
            path.contains("fishing_rod") -> 1
            path.contains("bow") -> 2
            path.contains("pickaxe") -> 6
            path.contains("mattock") -> 8
            path.contains("battle_axe") -> 8
            path.contains("war_hammer") -> 10
            path.contains("hatchet") -> 2
            path.contains("dagger") -> 2
            path.contains("knife") -> 2
            path.contains("cudgel") -> 2
            path.contains("axe") -> 6
            path.contains("shovel") -> 2
            path.contains("hoe") -> 4
            path.contains("scythe") -> 4
            path.contains("shears") -> 4
            path.contains("sword") -> 4
            else -> 2
        }
    }

    private fun isChainMail(path: String): Boolean = path.contains("chainmail")

    fun getAnvilDamageStage(): Int = anvilEntity?.getDamageStage() ?: 0
    fun getRepairAmount(): Int = repairAmount

    fun setItemName(name: String) {
        repairedItemName = name.trim()
        updateRepairResult()
    }

    fun getAnvilDamage(): Int = clientAnvilDamage
    fun getAnvilMaxDurability(): Int = clientAnvilMaxDurability

    fun onResultTaken(player: Player) {
        val inputStack = input.getItem(0)
        if (inputStack.isEmpty()) return
        val materialStack = input.getItem(1)
        val toConsume = stackSizeToBeUsedInRepair
        if (toConsume > 0 && !materialStack.isEmpty) {
            if (materialStack.count > toConsume) materialStack.shrink(toConsume) else materialStack.count = 0
        }
        if (anvilEntity != null && stackSizeToBeUsedInRepair > 0) {
            val level = anvilEntity.level
            val pos = anvilPos
            if (level != null) {
                val current = level.getBlockEntity(pos) as? TileEntityMetalAnvil
                current?.let { entity ->
                    val block = entity.blockState.block as? BlockMetalAnvil
                    val totalRepaired = repairAmount * stackSizeToBeUsedInRepair
                    val anvilDamage = block?.calculateAnvilDurabilityLoss(inputStack, totalRepaired) ?: 0
                    entity.addDamage(level, pos, anvilDamage)
                }
            }
        }
        inputStack.shrink(1)
        updateRepairResult()
    }
}
