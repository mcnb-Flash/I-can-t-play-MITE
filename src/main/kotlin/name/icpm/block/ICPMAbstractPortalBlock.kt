package name.icpm.block

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.EnumProperty
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.VoxelShape
import name.icpm.common.ICPMPortalHandler

/**
 * ICPM 传送门方块基类（Forge 1.20.1 经典传送方式）。
 *
 * 1.21.1 原版 [net.minecraft.world.level.block.Portal] 接口（`getPortalDestination` / `DimensionTransition`）
 * 在 1.20.1 不存在，因此这里不实现该接口，改由 [name.icpm.common.ICPMPortalEventHandler] 在
 * 实体 tick 中检测传送门方块并调用 [ICPMPortalHandler.teleport]（经典 `Entity.changeDimension`）。
 *
 * 三种传送门（地下世界 / 返回 / 地狱）共用 AXIS 属性与碰撞盒；具体传送方向由各子类的 [portalType] 决定。
 */
abstract class ICPMAbstractPortalBlock(properties: Properties) : Block(properties) {

    companion object {
        @JvmField
        val AXIS: EnumProperty<Direction.Axis> = EnumProperty.create(
            "axis", Direction.Axis::class.java
        ) { it == Direction.Axis.X || it == Direction.Axis.Z }

        val X_SHAPE: VoxelShape = Block.box(0.0, 0.0, 4.0, 16.0, 16.0, 12.0)
        val Z_SHAPE: VoxelShape = Block.box(4.0, 0.0, 0.0, 12.0, 16.0, 16.0)
    }

    init {
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X))
    }

    abstract fun portalType(): ICPMPortalHandler.PortalType

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(AXIS)
    }

    override fun getShape(
        state: BlockState,
        level: BlockGetter,
        pos: BlockPos,
        context: CollisionContext
    ): VoxelShape = if (state.getValue(AXIS) == Direction.Axis.X) X_SHAPE else Z_SHAPE

    override fun getCollisionShape(
        state: BlockState,
        level: BlockGetter,
        pos: BlockPos,
        context: CollisionContext
    ): VoxelShape = Block.box(0.0, 0.0, 0.0, 0.0, 0.0, 0.0)

    override fun propagatesSkylightDown(state: BlockState, level: BlockGetter, pos: BlockPos): Boolean = true

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.MODEL

    override fun getShadeBrightness(state: BlockState, level: BlockGetter, pos: BlockPos): Float = 1.0f

    override fun animateTick(state: BlockState, level: Level, pos: BlockPos, random: RandomSource) {
        if (random.nextInt(100) == 0) {
            level.addParticle(
                net.minecraft.core.particles.ParticleTypes.PORTAL,
                pos.x + random.nextDouble(),
                pos.y + random.nextDouble(),
                pos.z + random.nextDouble(),
                0.0, 0.0, 0.0
            )
        }
    }

    /**
     * 传送触发点：实体进入传送门方块时调用（服务端），延迟到本 tick 末尾执行 [ICPMPortalHandler.teleport]。
     * 延迟原因：避免在 Entity.checkInsideBlocks 遍历方块时同步 changeDimension；
     * 且同一 tick 内多次进入不同传送门格时，靠 [ICPMPortalHandler.teleport] 内部的
     * setPortalCooldown + 本处的 isOnPortalCooldown 复检，保证只传送一次。
     */
    override fun entityInside(state: BlockState, level: Level, pos: BlockPos, entity: Entity) {
        if (level.isClientSide) return
        if (entity.isOnPortalCooldown) return
        val server = level.server ?: return
        val serverLevel = level as ServerLevel
        val type = portalType()
        server.execute {
            if (entity.isRemoved) return@execute
            if (entity.isOnPortalCooldown) return@execute
            ICPMPortalHandler.teleport(serverLevel, entity, pos, type)
        }
    }
}
