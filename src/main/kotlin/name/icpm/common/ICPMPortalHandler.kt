package name.icpm.common

import name.icpm.ICPM
import name.icpm.block.BlockRunestone
import name.icpm.block.HellPortalBlock
import name.icpm.block.ICPMAbstractPortalBlock
import name.icpm.block.ICPMPortalShape
import name.icpm.block.ReturnPortalBlock
import name.icpm.block.UnderworldPortalBlock
import name.icpm.ICPMBlocks
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.level.Level
import net.minecraft.world.level.biome.Biomes
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraftforge.common.util.ITeleporter
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.util.function.Function

/**
 * ICPM 传送门传送逻辑（Forge 1.20.1 移植）。
 *
 * 与 1.21.1 的差异：1.20.1 没有原版 [net.minecraft.world.level.block.Portal] 接口 /
 * [net.minecraft.world.level.portal.DimensionTransition]，因此传送改用 Forge 的
 * [ITeleporter]（[Entity.changeDimension] 的 Forge 扩展），可精确指定落点坐标。
 * 同维度符文门传送用 [Entity.teleportTo]。
 *
 * 传送规则见各 portal block 与 [PortalType]。
 */
object ICPMPortalHandler {

    private val LOGGER: Logger = LoggerFactory.getLogger("ICPM-Portal")

    val UNDERWORLD_KEY: ResourceKey<Level> = ResourceKey.create(
        Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "underworld")
    )

    private const val NETHER_SCALE = 8
    private const val PAIRED_SEARCH_RADIUS = 16

    enum class PortalType { UNDERWORLD, RETURN, HELL }

    // ===================== 符文门 =====================
    enum class RunegateMetal { MITHRIL, ADAMANTIUM, NETHERITE }

    private const val RUNEGATE_MITHRIL_RADIUS = 5000
    private const val RUNEGATE_ADAMANTIUM_RADIUS = 40000
    private const val RUNEGATE_NETHERITE_RADIUS = 80000

    fun getRunegateMetal(level: Level, portalPos: BlockPos, axis: Direction.Axis): RunegateMetal? {
        val shape = ICPMPortalShape(level, portalPos, axis)
        val bl = shape.bottomLeft ?: return null
        if (shape.width < 2 || shape.height < 3) return null
        val rightDir = if (axis == Direction.Axis.X) Direction.WEST else Direction.SOUTH
        val w = shape.width
        val h = shape.height
        val cornerBL = bl.relative(rightDir, -1).below()
        val cornerBR = bl.relative(rightDir, w).below()
        val cornerTL = bl.relative(rightDir, -1).above(h)
        val cornerTR = bl.relative(rightDir, w).above(h)
        val sBL = level.getBlockState(cornerBL)
        val sBR = level.getBlockState(cornerBR)
        val sTL = level.getBlockState(cornerTL)
        val sTR = level.getBlockState(cornerTR)
        if (sBL.block !is BlockRunestone || sBR.block !is BlockRunestone
            || sTL.block !is BlockRunestone || sTR.block !is BlockRunestone) return null
        val rBL = sBL.block as BlockRunestone
        val rBR = sBR.block as BlockRunestone
        val rTL = sTL.block as BlockRunestone
        val rTR = sTR.block as BlockRunestone
        if (rBL.metal == rBR.metal && rBL.metal == rTL.metal && rBL.metal == rTR.metal) {
            return when (rBL.metal) {
                BlockRunestone.MetalType.MITHRIL -> RunegateMetal.MITHRIL
                BlockRunestone.MetalType.ADAMANTIUM -> RunegateMetal.ADAMANTIUM
                BlockRunestone.MetalType.NETHERITE -> RunegateMetal.NETHERITE
            }
        }
        return null
    }

    private fun getRunegateSeed(level: Level, portalPos: BlockPos, axis: Direction.Axis): Int {
        val shape = ICPMPortalShape(level, portalPos, axis)
        val rightDir = if (axis == Direction.Axis.X) Direction.WEST else Direction.SOUTH
        val bl = shape.bottomLeft ?: return 0
        val w = shape.width
        val h = shape.height
        val cornerBL = bl.relative(rightDir, -1).below()
        val cornerBR = bl.relative(rightDir, w).below()
        val cornerTL = bl.relative(rightDir, -1).above(h)
        val cornerTR = bl.relative(rightDir, w).above(h)
        val vBL = level.getBlockState(cornerBL).getValue(BlockRunestone.VARIANT)
        val vBR = level.getBlockState(cornerBR).getValue(BlockRunestone.VARIANT)
        val vTL = level.getBlockState(cornerTL).getValue(BlockRunestone.VARIANT)
        val vTR = level.getBlockState(cornerTR).getValue(BlockRunestone.VARIANT)
        return vBL + (vBR shl 4) + (vTL shl 8) + (vTR shl 12)
    }

    private fun getRunegateDestinationCoords(
        world: ServerLevel, portalPos: BlockPos, axis: Direction.Axis, metal: RunegateMetal
    ): IntArray {
        val seed = getRunegateSeed(world, portalPos, axis)
        var x = 0
        var z = 0
        if (seed != 0) {
            val radius = when (metal) {
                RunegateMetal.MITHRIL -> RUNEGATE_MITHRIL_RADIUS
                RunegateMetal.ADAMANTIUM -> RUNEGATE_ADAMANTIUM_RADIUS
                RunegateMetal.NETHERITE -> RUNEGATE_NETHERITE_RADIUS
            }
            val random = java.util.Random(seed.toLong())
            for (attempts in 0 until 4) {
                x = random.nextInt(radius * 2) - radius
                z = random.nextInt(radius * 2) - radius
                if (metal != RunegateMetal.MITHRIL) {
                    while ((x * x + z * z) < (radius / 2) * (radius / 2)) {
                        x = random.nextInt(radius * 2) - radius
                        z = random.nextInt(radius * 2) - radius
                    }
                }
                if (!world.getBiome(BlockPos(x, world.minBuildHeight, z)).`is`(Biomes.OCEAN)) break
            }
        }
        val safe = findSafeDestination(world, x, z)
        if (safe == null) {
            val p = BlockPos(x, 64, z)
            if (!isPassable(world, x, 64, z)) world.setBlockAndUpdate(p, Blocks.AIR.defaultBlockState())
            if (!isPassable(world, x, 65, z)) world.setBlockAndUpdate(p.above(), Blocks.AIR.defaultBlockState())
            return intArrayOf(x, 64, z)
        }
        return safe
    }

    private fun getAxis(state: BlockState): Direction.Axis {
        val block = state.block
        return when (block) {
            is UnderworldPortalBlock -> state.getValue(ICPMAbstractPortalBlock.AXIS)
            is ReturnPortalBlock -> state.getValue(ICPMAbstractPortalBlock.AXIS)
            is HellPortalBlock -> state.getValue(ICPMAbstractPortalBlock.AXIS)
            else -> Direction.Axis.X
        }
    }

    private fun teleportRunegate(level: ServerLevel, entity: Entity, portalPos: BlockPos, metal: RunegateMetal): Boolean {
        val dest = getRunegateDestinationCoords(level, portalPos, getAxis(level.getBlockState(portalPos)), metal)
        entity.setPortalCooldown()
        val dx = dest[0] + 0.5
        val dy = dest[1] + 0.1
        val dz = dest[2] + 0.5
        entity.teleportTo(dx, dy, dz)
        return true
    }

    /**
     * 执行传送。返回 true 表示成功传送。
     */
    fun teleport(currentLevel: ServerLevel, entity: Entity, portalPos: BlockPos, type: PortalType): Boolean {
        val runegate = getRunegateMetal(currentLevel, portalPos, getAxis(currentLevel.getBlockState(portalPos)))
        if (runegate != null) return teleportRunegate(currentLevel, entity, portalPos, runegate)

        val plan = computePortalPlan(currentLevel, entity, type) ?: return false
        entity.setPortalCooldown()

        if (plan.portalToCreate != null) {
            findOrCreatePairedPortal(plan.targetLevel, plan.safe[0], plan.safe[1], plan.safe[2], plan.portalToCreate)
        }

        val x = plan.safe[0] + 0.5
        val y = plan.safe[1] + 0.1
        val z = plan.safe[2] + 0.5
        return changeDimensionTo(entity, plan.targetLevel, x, y, z, entity.yRot, entity.xRot)
    }

    private fun changeDimensionTo(
        entity: Entity, targetLevel: ServerLevel, x: Double, y: Double, z: Double, yaw: Float, pitch: Float
    ): Boolean {
        val key = targetLevel.dimension()
        val teleporter = object : ITeleporter {
            override fun placeEntity(
                e: Entity, currentWorld: ServerLevel, destWorld: ServerLevel, yRot: Float,
                repositionEntity: Function<Boolean, Entity>
            ): Entity {
                val repositioned = repositionEntity.apply(false)
                repositioned.teleportTo(x, y, z)
                repositioned.setYRot(yaw)
                repositioned.setXRot(pitch)
                return repositioned
            }
        }
        return entity.changeDimension(targetLevel, teleporter) != null
    }

    private class PortalPlan(
        val targetLevel: ServerLevel,
        val safe: IntArray,
        val portalToCreate: Block?
    )

    private fun computePortalPlan(currentLevel: ServerLevel, entity: Entity, type: PortalType): PortalPlan? {
        val sourceDimension = currentLevel.dimension()
        val targetDimension = resolveTargetDimension(sourceDimension, type) ?: run {
            LOGGER.warn("ICPM-Portal: 无法确定目标维度 from {}", sourceDimension)
            return null
        }
        val targetLevel = currentLevel.server?.getLevel(targetDimension) ?: run {
            LOGGER.warn("ICPM-Portal: 目标维度 {} 不存在，无法传送", targetDimension)
            return null
        }

        val srcX = entity.blockPosition().x
        val srcZ = entity.blockPosition().z

        savePositionOnTeleport(entity, sourceDimension, targetDimension, srcX, srcZ)

        var destX: Int
        var destZ: Int
        var portalToCreate: Block? = null

        if (type == PortalType.RETURN) {
            val spawnPos = targetLevel.sharedSpawnPos
            destX = spawnPos.x
            destZ = spawnPos.z
        } else {
            val remembered = getRememberedPosition(entity, sourceDimension, targetDimension)
            val returnBlock = getReturnPortalBlock(sourceDimension, targetDimension)
            if (remembered != null && returnBlock != null) {
                val existing = findExistingPairedPortal(targetLevel, remembered[0], remembered[1], remembered[2], returnBlock)
                if (existing != null) {
                    var portalBottomY = existing.y
                    while (portalBottomY > targetLevel.minBuildHeight
                        && targetLevel.getBlockState(BlockPos(existing.x, portalBottomY - 1, existing.z)).block == returnBlock) {
                        portalBottomY--
                    }
                    val safe = intArrayOf(existing.x, portalBottomY, existing.z)
                    LOGGER.info("ICPM-Portal: 复用已有配对传送门 at {}，落点 ({},{},{})", existing, safe[0], safe[1], safe[2])
                    return PortalPlan(targetLevel, safe, null)
                }
                val safe = findSafeDestinationNear(targetLevel, remembered[0], remembered[2], remembered[1])
                if (safe == null) {
                    LOGGER.warn("ICPM-Portal: 目标维度 {} 未找到安全落点", targetDimension)
                    return null
                }
                portalToCreate = returnBlock
                return PortalPlan(targetLevel, safe, portalToCreate)
            } else {
                val computed = computeDestinationCoords(targetDimension, sourceDimension, srcX, srcZ)
                destX = computed[0]
                destZ = computed[1]
                portalToCreate = returnBlock
                if (returnBlock != null) {
                    val existing = findExistingPairedPortal(targetLevel, destX, 0, destZ, returnBlock)
                    if (existing != null) {
                        var existingBottomY = existing.y
                        while (existingBottomY > targetLevel.minBuildHeight
                            && targetLevel.getBlockState(BlockPos(existing.x, existingBottomY - 1, existing.z)).block == returnBlock) {
                            existingBottomY--
                        }
                        LOGGER.info("ICPM-Portal: 目标落点 ({},{}) 附近发现已有配对传送门 at {}，复用（不新建）", destX, destZ, existing)
                        return PortalPlan(targetLevel, intArrayOf(existing.x, existingBottomY, existing.z), null)
                    }
                }
            }
        }

        val safe = findSafeDestination(targetLevel, destX, destZ) ?: run {
            LOGGER.warn("ICPM-Portal: 目标维度 {} 未找到安全落点", targetDimension)
            return null
        }
        return PortalPlan(targetLevel, safe, portalToCreate)
    }

    private fun findExistingPairedPortal(
        level: ServerLevel, centerX: Int, centerY: Int, centerZ: Int, returnPortalBlock: Block
    ): BlockPos? {
        for (pos in BlockPos.betweenClosed(
            centerX - PAIRED_SEARCH_RADIUS, level.minBuildHeight, centerZ - PAIRED_SEARCH_RADIUS,
            centerX + PAIRED_SEARCH_RADIUS, level.maxBuildHeight, centerZ + PAIRED_SEARCH_RADIUS
        )) {
            if (level.getBlockState(pos).block == returnPortalBlock) return pos
        }
        return null
    }

    private fun resolveTargetDimension(source: ResourceKey<Level>, type: PortalType): ResourceKey<Level>? = when (type) {
        PortalType.UNDERWORLD -> if (source == UNDERWORLD_KEY) Level.OVERWORLD else UNDERWORLD_KEY
        PortalType.RETURN -> Level.OVERWORLD
        PortalType.HELL -> if (source == Level.NETHER) UNDERWORLD_KEY else Level.NETHER
    }

    private fun getRememberedPosition(entity: Entity, source: ResourceKey<Level>, target: ResourceKey<Level>): IntArray? {
        if (entity !is ServerPlayer) return null
        if (source == UNDERWORLD_KEY && target == Level.OVERWORLD) return PortalPositionStorage.getOverworldPosition(entity)
        if (source == Level.NETHER && target == UNDERWORLD_KEY) return PortalPositionStorage.getUnderworldPosition(entity)
        return null
    }

    private fun savePositionOnTeleport(entity: Entity, source: ResourceKey<Level>, target: ResourceKey<Level>, x: Int, z: Int) {
        if (entity !is ServerPlayer) return
        if (source == Level.OVERWORLD && target == UNDERWORLD_KEY) {
            PortalPositionStorage.saveOverworldPosition(entity, x, entity.blockPosition().y, z)
        }
        if (source == UNDERWORLD_KEY && target == Level.NETHER) {
            PortalPositionStorage.saveUnderworldPosition(entity, x, entity.blockPosition().y, z)
        }
    }

    private fun getReturnPortalBlock(source: ResourceKey<Level>, target: ResourceKey<Level>): Block? {
        if ((source == Level.OVERWORLD && target == UNDERWORLD_KEY) || (source == UNDERWORLD_KEY && target == Level.OVERWORLD)) {
            return ICPMBlocks.UNDERWORLD_PORTAL.get()
        }
        if ((source == UNDERWORLD_KEY && target == Level.NETHER) || (source == Level.NETHER && target == UNDERWORLD_KEY)) {
            return ICPMBlocks.HELL_PORTAL.get()
        }
        return null
    }

    private fun computeDestinationCoords(target: ResourceKey<Level>, source: ResourceKey<Level>, srcX: Int, srcZ: Int): IntArray {
        val destX: Int
        val destZ: Int
        when {
            target == Level.OVERWORLD -> {
                destX = srcX * NETHER_SCALE
                destZ = srcZ * NETHER_SCALE
            }
            source == Level.OVERWORLD -> {
                destX = srcX / NETHER_SCALE
                destZ = srcZ / NETHER_SCALE
            }
            else -> {
                destX = srcX
                destZ = srcZ
            }
        }
        return intArrayOf(destX, destZ)
    }

    private fun findSafeDestination(level: ServerLevel, x: Int, z: Int): IntArray? {
        if (level.dimension() == UNDERWORLD_KEY) {
            val top = level.maxBuildHeight - 2
            for (y in top downTo 1) {
                if (isGoodSpotForPlayerToAppearAt(level, x, y, z)) return intArrayOf(x, y, z)
            }
            val pos = BlockPos(x, 64, z)
            if (!isPassable(level, x, 64, z)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
            if (!isPassable(level, x, 65, z)) level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState())
            return intArrayOf(x, 64, z)
        }

        var maxY = level.maxBuildHeight - 1
        if (level.dimensionType().hasCeiling()) {
            for (y in maxY downTo level.minBuildHeight) {
                if (isSolid(level, x, y, z)) {
                    maxY = y - 1
                    break
                }
            }
        }
        for (y in maxY downTo level.minBuildHeight) {
            if (isPassable(level, x, y, z) && isPassable(level, x, y + 1, z)) {
                var groundY = y
                while (groundY > level.minBuildHeight && isPassable(level, x, groundY - 1, z)) groundY--
                if (groundY <= level.minBuildHeight) groundY = 64
                return intArrayOf(x, groundY, z)
            }
        }
        val pos = BlockPos(x, 64, z)
        if (!isPassable(level, x, 64, z)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
        if (!isPassable(level, x, 65, z)) level.setBlockAndUpdate(pos.above(), Blocks.AIR.defaultBlockState())
        return intArrayOf(x, 64, z)
    }

    private fun findSafeDestinationNear(level: ServerLevel, x: Int, z: Int, preferredY: Int): IntArray? {
        var maxY = level.maxBuildHeight - 1
        if (level.dimensionType().hasCeiling()) {
            for (y in maxY downTo level.minBuildHeight) {
                if (isSolid(level, x, y, z)) {
                    maxY = y - 1
                    break
                }
            }
        }
        val top = minOf(preferredY + 3, maxY)
        val bottom = maxOf(level.minBuildHeight + 1, preferredY - 6)
        for (y in top downTo bottom) {
            if (isPassable(level, x, y, z) && isPassable(level, x, y + 1, z)) {
                var groundY = y
                while (groundY > level.minBuildHeight && isPassable(level, x, groundY - 1, z)) groundY--
                if (groundY <= level.minBuildHeight) groundY = y
                return intArrayOf(x, groundY, z)
            }
        }
        return findSafeDestination(level, x, z)
    }

    private fun isGoodSpotForPlayerToAppearAt(level: ServerLevel, x: Int, y: Int, z: Int): Boolean {
        if (!isPassable(level, x, y, z)) return false
        if (!isPassable(level, x, y + 1, z)) return false
        if (!isSolid(level, x, y - 1, z)) return false
        val below = level.getBlockState(BlockPos(x, y - 1, z))
        if (below.block == Blocks.LAVA) return false
        if (below.block == Blocks.BEDROCK) return false
        return true
    }

    private fun isPassable(level: ServerLevel, x: Int, y: Int, z: Int): Boolean {
        if (y < level.minBuildHeight || y > level.maxBuildHeight) return false
        val pos = BlockPos(x, y, z)
        val state = level.getBlockState(pos)
        if (state.isAir) return true
        return state.getCollisionShape(level, pos).isEmpty
    }

    private fun isSolid(level: ServerLevel, x: Int, y: Int, z: Int): Boolean {
        val pos = BlockPos(x, y, z)
        val state = level.getBlockState(pos)
        return !state.getCollisionShape(level, pos).isEmpty
    }

    private fun findOrCreatePairedPortal(level: ServerLevel, destX: Int, destY: Int, destZ: Int, returnPortalBlock: Block) {
        for (pos in BlockPos.betweenClosed(
            destX - PAIRED_SEARCH_RADIUS, level.minBuildHeight, destZ - PAIRED_SEARCH_RADIUS,
            destX + PAIRED_SEARCH_RADIUS, level.maxBuildHeight, destZ + PAIRED_SEARCH_RADIUS
        )) {
            if (level.getBlockState(pos).block == returnPortalBlock) {
                LOGGER.info("ICPM-Portal: 找到配对传送门 at {}", pos)
                return
            }
        }
        createObsidianPortalFrame(level, BlockPos(destX, destY, destZ), returnPortalBlock)
    }

    private fun createObsidianPortalFrame(level: ServerLevel, center: BlockPos, portalBlock: Block) {
        val interiorBottomLeft = center.offset(-1, 0, 0)
        val axis = Direction.Axis.X
        var portalState = portalBlock.defaultBlockState().setValue(ICPMAbstractPortalBlock.AXIS, axis)

        for (i in -1..2) {
            level.setBlockAndUpdate(interiorBottomLeft.offset(i, -1, 0), Blocks.OBSIDIAN.defaultBlockState())
        }
        for (i in -1..2) {
            level.setBlockAndUpdate(interiorBottomLeft.offset(i, 3, 0), Blocks.OBSIDIAN.defaultBlockState())
        }
        for (j in 0..2) {
            level.setBlockAndUpdate(interiorBottomLeft.offset(-1, j, 0), Blocks.OBSIDIAN.defaultBlockState())
        }
        for (j in 0..2) {
            level.setBlockAndUpdate(interiorBottomLeft.offset(2, j, 0), Blocks.OBSIDIAN.defaultBlockState())
        }
        for (i in 0..1) {
            for (j in 0..2) {
                level.setBlockAndUpdate(interiorBottomLeft.offset(i, j, 0), portalState)
            }
        }
        LOGGER.info("ICPM-Portal: 在 {} 创建黑曜石框架 + {}", interiorBottomLeft, portalBlock)
    }
}
