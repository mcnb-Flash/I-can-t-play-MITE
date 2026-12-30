package name.icpm.blockentity

import name.icpm.block.BlockMetalAnvil
import name.icpm.inventory.MetalAnvilMenu
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket
import net.minecraft.world.MenuProvider
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.AbstractContainerMenu
import net.minecraft.world.inventory.ContainerLevelAccess
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.AnvilBlock
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntity
import net.minecraft.world.level.block.state.BlockState

/**
 * 金属砧方块实体（Forge 1.20.1 移植）。
 *
 * 存储砧的损坏值 damage（NBT "Damage"）；addDamage 按阈值切换方块变体 / 销毁。
 * 同时实现 [MenuProvider]：服务端 createMenu 打开 [MetalAnvilMenu]。
 */
class TileEntityMetalAnvil(
    pos: BlockPos,
    state: BlockState,
    val metalType: BlockMetalAnvil.MetalType
) : BlockEntity(ICPMBlockEntities.METAL_ANVIL.get(), pos, state), MenuProvider {

    companion object {
        @JvmStatic
        fun create(pos: BlockPos, state: BlockState): TileEntityMetalAnvil {
            val block = state.block as? BlockMetalAnvil
            val metalType = block?.metalType ?: BlockMetalAnvil.MetalType.IRON
            return TileEntityMetalAnvil(pos, state, metalType)
        }
    }

    var damage: Int = 0
        private set

    fun addDamage(level: Level, pos: BlockPos, amount: Int) {
        if (level.isClientSide) return
        this.damage += amount
        val blockAt = level.getBlockState(pos).block
        val damageStage = getDamageStage()
        if (damageStage >= 3) {
            level.destroyBlock(pos, false)
            return
        }
        if (blockAt is BlockMetalAnvil) {
            val state = level.getBlockState(pos)
            if (state.getValue(BlockMetalAnvil.STAGE) != damageStage) {
                level.setBlock(pos, state.setValue(BlockMetalAnvil.STAGE, damageStage), 2)
            }
        } else if (blockAt is AnvilBlock) {
            val target = when (damageStage) {
                1 -> Blocks.CHIPPED_ANVIL
                2 -> Blocks.DAMAGED_ANVIL
                else -> Blocks.ANVIL
            }
            val facing = level.getBlockState(pos).getValue(BlockMetalAnvil.FACING)
            val newState = target.defaultBlockState().setValue(BlockMetalAnvil.FACING, facing)
            level.setBlock(pos, newState, 2)
        }
        setChanged()
        level.sendBlockUpdated(pos, level.getBlockState(pos), level.getBlockState(pos), 3)
    }

    fun getDamageStage(): Int {
        val block = this.blockState.block as? BlockMetalAnvil ?: return 0
        return block.getDamageStage(this.damage)
    }

    fun getDurabilityPercentage(): Float {
        val block = this.blockState.block as? BlockMetalAnvil ?: return 1.0f
        return 1.0f - (this.damage.toFloat() / block.maxDurability.toFloat())
    }

    fun isDestroyed(): Boolean = getDamageStage() >= 3

    override fun load(valueInput: CompoundTag) {
        super.load(valueInput)
        this.damage = valueInput.getInt("Damage")
    }

    override fun saveAdditional(valueOutput: CompoundTag) {
        super.saveAdditional(valueOutput)
        valueOutput.putInt("Damage", this.damage)
    }

    override fun getUpdatePacket(): Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> {
        return ClientboundBlockEntityDataPacket.create(this)
    }

    // ==================== MenuProvider ====================
    override fun getDisplayName(): Component = Component.translatable("container.icpm.metal_anvil")

    override fun createMenu(id: Int, playerInventory: Inventory, player: Player): AbstractContainerMenu {
        return MetalAnvilMenu(id, playerInventory, ContainerLevelAccess.create(level!!, getBlockPos()), this, getBlockPos())
    }
}
