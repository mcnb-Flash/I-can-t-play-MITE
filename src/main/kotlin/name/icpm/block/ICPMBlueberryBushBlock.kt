package name.icpm.block

import name.icpm.ICPMItems
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.util.RandomSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.ShearsItem
import net.minecraft.world.item.context.BlockPlaceContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.BushBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.IntegerProperty
import net.minecraft.world.phys.BlockHitResult

/**
 * 蓝莓丛 —— R196 BlockBush(blueberry) 移植（简化两态）：
 * - age=1 有果（森林生成即此态）：右键摘果 → 掉 1~2 蓝莓并回 age=0。
 * - age=0 无果：骨粉催熟回 age=1；随机刻 1/8 自然再结果。
 * - 剪刀右键剪取整丛（方块物品掉落）。
 *
 * 1.20.1 差异：Fabric 的 `useWithoutItem` / `useItemOn` 合并为单一 `use`（按手持物分支）。
 */
class ICPMBlueberryBushBlock(properties: BlockBehaviour.Properties) : BushBlock(properties) {

    companion object {
        val AGE: IntegerProperty = IntegerProperty.create("age", 0, 1)
    }

    init {
        registerDefaultState(this.stateDefinition.any().setValue(AGE, 1))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(AGE)
    }

    override fun isRandomlyTicking(state: BlockState): Boolean = true

    override fun randomTick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        if (state.getValue(AGE) == 0 && random.nextInt(8) == 0) {
            level.setBlock(pos, state.setValue(AGE, 1), 2)
        }
    }

    override fun getStateForPlacement(context: BlockPlaceContext): BlockState = defaultBlockState()

    override fun use(state: BlockState, level: Level, pos: BlockPos, player: Player, hand: InteractionHand, hit: BlockHitResult): InteractionResult {
        val stack = player.getItemInHand(hand)

        // 剪刀剪取整丛
        if (stack.item is ShearsItem) {
            if (!level.isClientSide) {
                val serverLevel = level as ServerLevel
                Block.popResource(serverLevel, pos, ItemStack(this.asItem()))
                serverLevel.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.0f, 1.0f)
                serverLevel.destroyBlock(pos, false)
                if (!player.abilities.instabuild) {
                    val slot = if (hand == InteractionHand.MAIN_HAND) EquipmentSlot.MAINHAND else EquipmentSlot.OFFHAND
                    stack.hurtAndBreak(1, player) {}
                }
            }
            return InteractionResult.SUCCESS
        }

        // 骨粉催熟空枝
        if (stack.`is`(Items.BONE_MEAL)) {
            if (state.getValue(AGE) == 0) {
                if (!level.isClientSide) {
                    level.setBlock(pos, state.setValue(AGE, 1), 2)
                    if (!player.abilities.instabuild) stack.shrink(1)
                }
                return InteractionResult.SUCCESS
            }
            return InteractionResult.PASS
        }

        // 摘果交互（仅 age=1）
        if (state.getValue(AGE) == 0) return InteractionResult.PASS
        if (level.isClientSide) return InteractionResult.SUCCESS
        val serverLevel = level as ServerLevel
        val n = 1 + serverLevel.random.nextInt(2)
        Block.popResource(serverLevel, pos, ItemStack(ICPMItems.BLUEBERRY.get(), n))
        serverLevel.setBlock(pos, state.setValue(AGE, 0), 2)
        return InteractionResult.SUCCESS
    }
}
