package name.icpm.block

import name.icpm.ICPMItems
import name.icpm.ICPMMenus
import name.icpm.blockentity.TileEntityMetalAnvil
import name.icpm.inventory.MetalAnvilMenu
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import net.minecraftforge.network.NetworkHooks

/**
 * 金属砧方块基类（Forge 1.20.1 移植）。
 *
 * 参考 ICPM R196：有耐久度系统（由方块实体 [TileEntityMetalAnvil] 承载），修复工具时损耗；
 * 每个金属 3 个损坏阶段（完好/chipped/damaged/销毁）；砧等级须 >= 被修工具材质等级；不消耗经验。
 *
 * 与 Fabric 1.21.1 差异：
 *   - 打开 UI：Fabric 用 `ExtendedScreenHandlerFactory`；此处由方块实体实现 [net.minecraft.world.MenuProvider]，
 *     `useWithoutItem` 调 `NetworkHooks.openScreen(player, be, buf->buf.writeBlockPos(pos))`。
 *   - 品质系数（QualityComponent）：1.20.1 无 Mojang DataComponents 注册体系，本端暂以 1.0f 处理（后续 mixin 阶段再接）。
 *   - 掉落携带 BE 数据：1.20.1 用 `BlockEntityTag` NBT（非 DataComponents.BLOCK_ENTITY_DATA）。
 */
class BlockMetalAnvil(
    val metalType: MetalType,
    private val defaultStage: Int,
    properties: Properties
) : Block(properties), EntityBlock {

    companion object {
        val FACING: EnumProperty<Direction> = BlockStateProperties.HORIZONTAL_FACING
        val STAGE: IntegerProperty = IntegerProperty.create("stage", 0, 2)

        val SHAPE_X = Block.box(0.0, 0.0, 2.0, 16.0, 16.0, 14.0)
        val SHAPE_Z = Block.box(2.0, 0.0, 0.0, 14.0, 16.0, 16.0)

        val RATIO_TOOL_TO_ARMOR: Float by lazy {
            ItemStack(Items.IRON_PICKAXE).maxDamage.toFloat() / maxOf(1, ItemStack(Items.IRON_BOOTS).maxDamage)
        }
        val RATIO_TOOL_TO_BOW: Float by lazy {
            ItemStack(ICPMItems.MITHRIL_SHOVEL.get()).maxDamage.toFloat() / maxOf(1, ItemStack(ICPMItems.MITHRIL_BOW.get()).maxDamage)
        }
    }

    private val BASE_DURABILITY_PER_NUGGET = 1600
    val maxDurability: Int = (BASE_DURABILITY_PER_NUGGET * 31 * metalType.durabilityFactor).toInt()

    init {
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STAGE, defaultStage))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(FACING, STAGE)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape {
        return if (state.getValue(FACING).axis == Direction.Axis.X) SHAPE_X else SHAPE_Z
    }

    override fun getCollisionShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape {
        return getShape(state, level, pos, context)
    }

    override fun use(state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult): InteractionResult {
        if (!level.isClientSide) {
            val blockEntity = level.getBlockEntity(pos) as? TileEntityMetalAnvil
            if (blockEntity != null) {
                NetworkHooks.openScreen(player as ServerPlayer, blockEntity) { buf -> buf.writeBlockPos(pos) }
            }
        }
        return InteractionResult.SUCCESS
    }

    override fun newBlockEntity(pos: BlockPos, state: BlockState): BlockEntity {
        return TileEntityMetalAnvil(pos, state, metalType)
    }

    private fun canRepair(toolStack: ItemStack, nuggetStack: ItemStack): Boolean {
        if (toolStack.isEmpty || nuggetStack.isEmpty) return false
        if (!toolStack.isDamageableItem) return false
        if (toolStack.damageValue <= 0) return false
        val toolMaterial = getToolMaterial(toolStack) ?: return false
        if (!canRepairMaterial(toolMaterial)) return false
        val nuggetMetal = getNuggetMetal(nuggetStack) ?: return false
        return nuggetMetal == toolMaterial
    }

    /**
     * 执行修复（ICPM 公式，品质系数暂以 1.0f 处理）。
     * 返回修复点数（>0 表示成功）。直接对 toolStack / nuggetStack 就地修改，并对 anvilEntity 施加损耗。
     */
    fun repairItem(toolStack: ItemStack, nuggetStack: ItemStack, player: Player, anvilEntity: TileEntityMetalAnvil, level: Level, pos: BlockPos): Int {
        val currentDamage = toolStack.damageValue
        val maxDamage = toolStack.maxDamage
        if (currentDamage <= 0) return 0

        val baseRepairAmount = calculateRepairAmount(toolStack, nuggetStack)
        val qualityMultiplier = 1.0f // 1.20.1 暂未接入 QualityComponent
        val repairAmount = (baseRepairAmount * qualityMultiplier).toInt()

        val newDamage = maxOf(0, currentDamage - repairAmount)
        toolStack.damageValue = newDamage
        nuggetStack.shrink(1)

        val anvilDamage = calculateAnvilDurabilityLoss(toolStack, repairAmount)
        anvilEntity.addDamage(level, pos, anvilDamage)

        val repairedAmount = currentDamage - newDamage
        player.displayClientMessage(
            net.minecraft.network.chat.Component.literal("修复了 $repairedAmount 点耐久（砧损耗 $anvilDamage）"), true
        )
        return repairedAmount
    }

    private fun calculateRepairAmount(toolStack: ItemStack, nuggetStack: ItemStack): Int {
        val id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(toolStack.item) ?: return 0
        val itemId = id.path
        val materialFactor = getMaterialFactor(nuggetStack.item)
        val isArmor = itemId.contains("helmet") || itemId.contains("chestplate") ||
                itemId.contains("leggings") || itemId.contains("boots")
        val isBow = itemId.contains("bow")
        val isFishingRod = itemId.contains("fishing_rod")
        return when {
            isArmor -> materialFactor.toInt()
            isBow -> when {
                itemId.contains("ancient_metal") -> 32
                itemId.contains("mithril") -> 64
                else -> 16
            }
            isFishingRod -> (2 * materialFactor).toInt()
            else -> (200 * materialFactor).toInt()
        }
    }

    private fun getMaterialFactor(nuggetItem: net.minecraft.world.item.Item): Float {
        return when (nuggetItem) {
            Items.IRON_NUGGET -> 8.0f
            Items.GOLD_NUGGET -> 2.0f
            ICPMItems.COPPER_NUGGET.get() -> 1.0f
            ICPMItems.SILVER_NUGGET.get() -> 4.0f
            ICPMItems.ANCIENT_METAL_NUGGET.get() -> 16.0f
            ICPMItems.MITHRIL_NUGGET.get() -> 64.0f
            ICPMItems.ADAMANTIUM_NUGGET.get() -> 256.0f
            ICPMItems.NETHERITE_NUGGET.get() -> 512.0f
            else -> 1.0f
        }
    }

    internal fun calculateAnvilDurabilityLoss(toolStack: ItemStack, repairAmount: Int): Int {
        val id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(toolStack.item) ?: return 0
        val itemId = id.path
        val isArmor = itemId.contains("helmet") || itemId.contains("chestplate") ||
                itemId.contains("leggings") || itemId.contains("boots")
        val isBow = itemId.contains("bow")
        val isFishingRod = itemId.contains("fishing_rod")
        val ratio = when {
            isArmor -> RATIO_TOOL_TO_ARMOR
            isBow -> RATIO_TOOL_TO_BOW
            isFishingRod -> RATIO_TOOL_TO_ARMOR / 9.0f
            else -> 1.0f
        }
        return (repairAmount * ratio).toInt()
    }

    private fun getToolMaterial(stack: ItemStack): MetalType? {
        if (stack.isEmpty || !stack.isDamageableItem) return null
        val id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.item) ?: return null
        val p = id.path
        return when {
            p.startsWith("copper_") -> MetalType.COPPER
            p.startsWith("silver_") -> MetalType.SILVER
            p.startsWith("iron_") -> MetalType.IRON
            p.startsWith("gold_") || p.startsWith("golden_") -> MetalType.GOLD
            p.startsWith("ancient_metal_") -> MetalType.ANCIENT_METAL
            p.startsWith("mithril_") -> MetalType.MITHRIL
            p.startsWith("adamantium_") -> MetalType.ADAMANTIUM
            p.startsWith("netherite_") -> MetalType.NETHERITE
            else -> null
        }
    }

    private fun getNuggetMetal(stack: ItemStack): MetalType? {
        val item = stack.item
        return when {
            item == ICPMItems.SILVER_NUGGET.get() -> MetalType.SILVER
            item == Items.IRON_NUGGET -> MetalType.IRON
            item == Items.GOLD_NUGGET -> MetalType.GOLD
            item == ICPMItems.COPPER_NUGGET.get() -> MetalType.COPPER
            item == ICPMItems.ANCIENT_METAL_NUGGET.get() -> MetalType.ANCIENT_METAL
            item == ICPMItems.MITHRIL_NUGGET.get() -> MetalType.MITHRIL
            item == ICPMItems.ADAMANTIUM_NUGGET.get() -> MetalType.ADAMANTIUM
            item == ICPMItems.NETHERITE_NUGGET.get() -> MetalType.NETHERITE
            else -> null
        }
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState {
        val state = this.defaultBlockState().setValue(FACING, context.horizontalDirection)
        val held = context.itemInHand
        if (held.damageValue > 0) {
            val stage = getDamageStage(held.damageValue)
            return state.setValue(STAGE, if (stage >= 3) 2 else stage)
        }
        return state
    }

    override fun spawnAfterBreak(state: BlockState, level: ServerLevel, pos: BlockPos, tool: ItemStack, dropExperience: Boolean) {
        val blockEntity = level.getBlockEntity(pos) as? TileEntityMetalAnvil
        val damage = blockEntity?.damage ?: 0
        if (damage < this.maxDurability) {
            val drop = ItemStack(this.asItem())
            drop.setDamageValue(damage)
            val tag = CompoundTag()
            tag.putInt("Damage", damage)
            drop.orCreateTag.put("BlockEntityTag", tag)
            Block.popResource(level, pos, drop)
        }
    }

    fun getDamageStage(damage: Int): Int {
        val factor = damage.toFloat() / maxDurability.toFloat()
        return when {
            factor >= 1.0f -> 3
            factor >= 0.8f -> 2
            factor >= 0.5f -> 1
            else -> 0
        }
    }

    fun getMinimumDamageForStage(stage: Int): Int {
        if (stage <= 0) return 0
        if (stage >= 3) return maxDurability
        var damage = 0
        while (getDamageStage(damage) < stage) damage++
        return damage
    }

    fun canRepairMaterial(toolMetal: MetalType): Boolean = this.metalType.level >= toolMetal.level

    enum class MetalType(
        val id: String,
        val level: Int,
        val durabilityFactor: Float
    ) {
        COPPER("copper", 2, 1.0f),
        SILVER("silver", 2, 4.0f),
        IRON("iron", 3, 8.0f),
        GOLD("gold", 2, 2.0f),
        ANCIENT_METAL("ancient_metal", 4, 16.0f),
        MITHRIL("mithril", 5, 64.0f),
        ADAMANTIUM("adamantium", 6, 256.0f),
        NETHERITE("netherite", 7, 512.0f)
    }
}
