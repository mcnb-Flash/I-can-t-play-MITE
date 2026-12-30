package name.icpm.item

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.chat.Component
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket
import net.minecraft.resources.ResourceKey
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.stats.Stats
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemUtils
import net.minecraft.world.item.Items
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.LiquidBlockContainer
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.gameevent.GameEvent
import net.minecraft.world.level.material.Fluid
import net.minecraft.world.level.material.FluidState
import net.minecraft.world.level.material.FlowingFluid
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/**
 * R196 水源·桶机制（忠实移植；Forge 1.20.1 适配）。
 *
 * 判决来源：R196 src_deobf ItemBucket.java + ItemVessel.java + Material.java
 *  - 接取：空桶右键源头——生存 / 非 ctrl 时**不删除液体块**（源头不消耗）；创造才删除。
 *    接岩浆先 roll 熔化：艾德曼 0%、金 20%、其余 0.01×(秘银耐久 64÷本材质耐久)。
 *  - 放置：满桶默认放**流动**液块（密闭沉降成源 / 开放扩散）；创造直接放源头。
 *  - 同液体取消：生存放置时目标 / 邻块已是同种液体 → 不放置、桶变空。
 *
 * 1.20.1 适配点（均已 javap 核实）：
 *  - `player.blockInteractionRange()` 不存在 → 用常量 reach（生存 4.5 / 创造 5.0）。
 *  - `LiquidBlockContainer.canPlaceLiquid` 为 4 参（无 player）。
 *  - `BlockState.canBeReplaced(Fluid)` 不存在 → 用 `state.block.canBeReplaced(state, fluid)`（BlockBehaviour）。
 *  - `Level.gameEvent(Entity, GameEvent, BlockPos)` 不存在 → 用 `ServerLevel.gameEvent(GameEvent, Vec3, Context)`。
 *  - `player.level()` 不存在 → `ServerPlayer.serverLevel()`。
 */
object ICPMBucketRules {

    // ===================== 元数据查询 =====================

    /** 桶的容器金属："iron" 或 ICPM 金属名。 */
    fun metalOf(stack: ItemStack): String {
        val b = stack.getItem() as? ICPMBucketItem ?: return "iron"
        return b.getMetal()
    }

    /** 取桶中流体：ICPM 自定义桶走 getContent()，原版铁桶三件套按物品判定。 */
    fun fluidOf(stack: ItemStack): Fluid {
        val item = stack.getItem()
        if (item is ICPMBucketItem) return item.getContent()
        return when (item) {
            Items.WATER_BUCKET -> Fluids.WATER
            Items.LAVA_BUCKET -> Fluids.LAVA
            else -> Fluids.EMPTY
        }
    }

    fun emptyBucketOf(metal: String): Item =
        if (metal == "iron") Items.BUCKET else (ICPMBuckets.emptyOf(metal) ?: Items.BUCKET)

    fun waterBucketOf(metal: String): Item =
        if (metal == "iron") Items.WATER_BUCKET else (ICPMBuckets.waterOf(metal) ?: Items.WATER_BUCKET)

    fun lavaBucketOf(metal: String): Item =
        if (metal == "iron") Items.LAVA_BUCKET else (ICPMBuckets.lavaOf(metal) ?: Items.LAVA_BUCKET)

    /** 是否属于本规则管辖的桶（仅流体桶：水 / 岩浆 / 空）。 */
    fun isR196Bucket(stack: ItemStack): Boolean {
        val item = stack.getItem()
        if (item !is BucketItem) return false
        val c = fluidOf(stack)
        if (c != Fluids.EMPTY && c != Fluids.WATER && c != Fluids.LAVA) return false
        // 仅原版铁桶三件套与 ICPM 金属桶；放过鱼类 / 粉雪等子类桶
        return item.javaClass == BucketItem::class.java || item is ICPMBucketItem
    }

    /**
     * R196 getChanceOfMeltingWhenFilledWithLava：
     * adamantium 0.0；gold 0.2；其余 0.01 × (mithril.durability 64 ÷ material.durability)。
     */
    fun meltChance(metal: String): Float = when (metal) {
        "adamantium" -> 0.0f
        "gold" -> 0.2f
        "copper", "silver" -> 0.01f * (64.0f / 4.0f)   // 16%
        "iron" -> 0.01f * (64.0f / 8.0f)               // 8%
        "ancient_metal" -> 0.01f * (64.0f / 16.0f)     // 4%
        "mithril" -> 0.01f * (64.0f / 64.0f)           // 1%
        else -> 0.01f
    }

    /** 材质是否被岩浆损毁（仅艾德曼 false）。 */
    fun destroyedByLava(metal: String): Boolean = metal != "adamantium"

    // ===================== use 入口 =====================

    /** R196 满桶 use 的统一入口（ICPMBucketItem.use 与原版铁桶事件共用）。 */
    fun handleUse(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        val bucket = stack.getItem() as? BucketItem ?: return InteractionResultHolder.pass(stack)
        if (!isR196Bucket(stack)) return InteractionResultHolder.pass(stack)

        val content = fluidOf(stack)
        val empty = content == Fluids.EMPTY
        val metal = metalOf(stack)
        val creative = player.abilities.instabuild

        val clipMode = if (empty) ClipContext.Fluid.SOURCE_ONLY else ClipContext.Fluid.NONE
        val hit = raycast(level, player, clipMode)
        if (hit.type != HitResult.Type.BLOCK) return InteractionResultHolder.pass(stack)

        val hitPos = hit.blockPos
        val face = hit.direction
        val adj = hitPos.relative(face)
        if (!level.mayInteract(player, hitPos) || !player.mayUseItemAt(adj, face, stack)) {
            return InteractionResultHolder.fail(stack)
        }

        return if (empty) {
            scoop(level, player, hand, stack, bucket, metal, creative, hitPos)
        } else {
            place(level, player, hand, stack, bucket, metal, creative, content, hit, hitPos, adj)
        }
    }

    /** 玩家视线块检测（1.20.1 无 blockInteractionRange()，用常量 reach）。 */
    private fun reachOf(player: Player): Double = if (player.abilities.instabuild) 5.0 else 4.5

    private fun raycast(level: Level, player: Player, fluidMode: ClipContext.Fluid): BlockHitResult {
        val eye = player.getEyePosition(1.0f)
        val look = player.getViewVector(1.0f)
        val reach = reachOf(player)
        return level.clip(
            ClipContext(
                eye,
                eye.add(look.x * reach, look.y * reach, look.z * reach),
                ClipContext.Block.OUTLINE, fluidMode, player
            )
        )
    }

    /** 空桶接取：源头不消耗（生存）；接岩浆 roll 熔化。 */
    private fun scoop(
        level: Level, player: Player, hand: InteractionHand,
        stack: ItemStack, bucket: BucketItem, metal: String,
        creative: Boolean, hitPos: BlockPos
    ): InteractionResultHolder<ItemStack> {
        val fs = level.getFluidState(hitPos)
        if (fs.isEmpty || !fs.isSource) return InteractionResultHolder.fail(stack)
        val src = fs.type
        val isWater = src == Fluids.WATER
        val isLava = src == Fluids.LAVA
        if (!isWater && !isLava) return InteractionResultHolder.fail(stack)

        val state = level.getBlockState(hitPos)
        // 接取仅对真实液块生效（水流 / 岩浆流均为 BucketPickup）
        if (state.block !is net.minecraft.world.level.block.BucketPickup) {
            return InteractionResultHolder.fail(stack)
        }

        // R196：仅创造删除被接液体块；生存普通接取不消耗源头
        if (creative) {
            level.setBlockAndUpdate(hitPos, Blocks.AIR.defaultBlockState())
            return InteractionResultHolder.success(stack) // 创造不消耗空桶
        }

        // R196 生存接岩浆熔化：roll 命中 → 整桶被岩浆吞没（源仍在）
        if (isLava) {
            val chance = meltChance(metal)
            if (chance > 0.0f && level.random.nextFloat() < chance) {
                level.playSound(null, hitPos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0f,
                    0.8f + level.random.nextFloat() * 0.4f)
                fireGameEvent(level, player, GameEvent.FLUID_PICKUP, hitPos)
                player.awardStat(Stats.ITEM_USED.get(bucket))
                val gone = ItemUtils.createFilledResult(stack, player, ItemStack.EMPTY)
                player.setItemInHand(hand, gone)
                return InteractionResultHolder.success(gone)
            }
        }

        // 接取成功：空桶 → 对应材质满桶（源不被删除）
        val filled = if (isLava) lavaBucketOf(metal) else waterBucketOf(metal)
        val result = ItemUtils.createFilledResult(stack, player, ItemStack(filled))
        level.playSound(null, hitPos, if (isLava) SoundEvents.BUCKET_FILL_LAVA else SoundEvents.BUCKET_FILL,
            SoundSource.BLOCKS, 1.0f, 1.0f)
        fireGameEvent(level, player, GameEvent.FLUID_PICKUP, hitPos)
        player.awardStat(Stats.ITEM_USED.get(bucket))
        player.setItemInHand(hand, result)
        return InteractionResultHolder.success(result)
    }

    /** 满桶放置：生存普通 = 流动液块（密闭沉降成源）；创造 = 源头；同液体取消。 */
    private fun place(
        level: Level, player: Player, hand: InteractionHand,
        stack: ItemStack, bucket: BucketItem, metal: String,
        creative: Boolean, content: Fluid, hit: BlockHitResult,
        hitPos: BlockPos, adj: BlockPos
    ): InteractionResultHolder<ItemStack> {
        // R196 同液体取消：生存时命中块 / 邻块已是同种液体 → 不放置，桶变空
        if (!creative &&
            (level.getFluidState(hitPos).type == content || level.getFluidState(adj).type == content)
        ) {
            val empty = ItemUtils.createFilledResult(stack, player, ItemStack(emptyBucketOf(metal)))
            player.setItemInHand(hand, empty)
            return InteractionResultHolder.success(empty)
        }

        val stateAtHit = level.getBlockState(hitPos)
        val canIntoHit = canPlaceInto(level, player, hitPos, stateAtHit, content)
        val target = if (canIntoHit) hitPos else adj
        val targetState = level.getBlockState(target)
        if (!canPlaceInto(level, player, target, targetState, content)) {
            return InteractionResultHolder.fail(stack) // 无处可放
        }

        val placed = if (creative) {
            // R196 创造：直接放源头（走原版 emptyContents 保留容器 / 石-岩浆交互）
            bucket.emptyContents(player, level, target, BlockHitResult(hit.location, hit.direction, target, false))
        } else {
            placeFlowing(player, level, target, targetState, content)
        }
        if (!placed) return InteractionResultHolder.fail(stack)

        if (!creative) {
            val empty = ItemUtils.createFilledResult(stack, player, ItemStack(emptyBucketOf(metal)))
            player.setItemInHand(hand, empty)
            return InteractionResultHolder.success(empty)
        }
        return InteractionResultHolder.success(stack)
    }

    /** 目标块是否可被该流体进入（可替换 或 液体容器且允许放置）。1.20.1 canPlaceLiquid 为 4 参。 */
    private fun canPlaceInto(level: Level, player: Player, pos: BlockPos, state: BlockState, content: Fluid): Boolean {
        val block = state.block
        return state.block.canBeReplaced(state, content) ||
            (block is LiquidBlockContainer && block.canPlaceLiquid(level, pos, state, content))
    }

    /**
     * R196 生存放置：默认放"流动"液块而非源头；若其密闭无可扩散方向，
     * 由延迟沉降检查结晶为源头。
     */
    private fun placeFlowing(player: Player, level: Level, pos: BlockPos, current: BlockState, content: Fluid): Boolean {
        val flowing: FluidState = (content as FlowingFluid).getFlowing(1, false)
        val container = current.block as? LiquidBlockContainer
        if (container != null && container.canPlaceLiquid(level, pos, current, content)) {
            container.placeLiquid(level, pos, current, flowing)
        } else {
            val placed = flowing.createLegacyBlock()
            if (!level.setBlock(pos, placed, 11)) return false
        }
        if (!level.isClientSide) {
            registerSettle(level, pos, content, flowing)
        }
        level.playSound(player, pos, if (content == Fluids.LAVA) SoundEvents.BUCKET_EMPTY_LAVA else SoundEvents.BUCKET_EMPTY,
            SoundSource.BLOCKS, 1.0f, 1.0f)
        fireGameEvent(level, player, GameEvent.FLUID_PLACE, pos)
        return true
    }

    /** 1.20.1 gameEvent：ServerLevel.gameEvent(GameEvent, Vec3, Context)。 */
    private fun fireGameEvent(level: Level, player: Player, event: GameEvent, pos: BlockPos) {
        if (level is ServerLevel) {
            level.gameEvent(event, Vec3.atCenterOf(pos), GameEvent.Context.of(player))
        }
    }

    // ===================== 密闭沉降成源（R196 scheduleBlockChange moving→still） =====================

    private data class SettleEntry(val fluid: Fluid, val placed: FluidState, val born: Long)

    private val PENDING: MutableMap<ResourceKey<Level>, MutableMap<BlockPos, SettleEntry>> = HashMap()

    private fun registerSettle(level: Level, pos: BlockPos, fluid: Fluid, placed: FluidState) {
        PENDING.computeIfAbsent(level.dimension()) { HashMap() }
            .put(pos.immutable(), SettleEntry(fluid, placed, level.gameTime))
    }

    /** 每服务端 tick 检查：流动液块若已无可扩散去向则结晶为源头。（由 Forge ServerTickEvent 调用） */
    fun onServerTick(server: MinecraftServer) {
        if (PENDING.isEmpty()) return
        for (dim in PENDING.keys.toList()) {
            val level = server.getLevel(dim)
            if (level == null) {
                PENDING.remove(dim)
                continue
            }
            val map = PENDING[dim] ?: continue
            for (e in map.entries.toList()) {
                val entry = e.value
                val age = level.gameTime - entry.born
                if (trySettle(level, e.key, entry) || age > 120) {
                    map.remove(e.key)
                }
            }
            if (map.isEmpty()) PENDING.remove(dim)
        }
    }

    private fun trySettle(level: ServerLevel, pos: BlockPos, entry: SettleEntry): Boolean {
        val cur = level.getFluidState(pos)
        if (cur.isEmpty || !cur.type.isSame(entry.fluid) || cur.isSource) {
            return true // 已变化 / 已是源 → 收尾
        }
        if (cur.amount != entry.placed.amount) {
            return true // 已变薄 / 扩散 → 不再结晶
        }
        if (level.getFluidState(pos.below()).type.isSame(entry.fluid)) {
            return false // 下方仍是同种液体 = 补给 / 流柱，非密闭 → 继续等
        }
        if (spreadable(level, pos.below(), entry.fluid) ||
            spreadable(level, pos.north(), entry.fluid) ||
            spreadable(level, pos.south(), entry.fluid) ||
            spreadable(level, pos.east(), entry.fluid) ||
            spreadable(level, pos.west(), entry.fluid)
        ) {
            return false // 还有去向，继续等
        }
        // 密闭 → 结晶为源头（R196 schedule moving→still）
        level.setBlockAndUpdate(pos, entry.fluid.defaultFluidState().createLegacyBlock())
        return true
    }

    /** 该方块是否可被流体流入（空气 / 可替换非液体）。 */
    private fun spreadable(level: Level, pos: BlockPos, fluid: Fluid): Boolean {
        val bs = level.getBlockState(pos)
        if (bs.isAir) return true
        return bs.fluidState.isEmpty && bs.block.canBeReplaced(bs, fluid)
    }

    // ===================== 服务端 ctrl 放源头（BucketSourcePacket 调用；网络包后续批次接） =====================

    fun placeSourceAt(player: ServerPlayer, stack: ItemStack, hand: InteractionHand, target: BlockPos) {
        val bucket = stack.getItem() as? BucketItem ?: return
        if (!isR196Bucket(stack)) return
        val content = fluidOf(stack)
        if (content != Fluids.WATER && content != Fluids.LAVA) return

        val level = player.serverLevel()
        val state = level.getBlockState(target)
        if (state.block is LiquidBlockContainer ||
            !state.block.canBeReplaced(state, content) ||
            level.getFluidState(target).type == content
        ) {
            player.sendSystemMessage(Component.translatable("bucket.icpm.cannot_place_source"))
            return
        }
        if (!player.abilities.instabuild && player.totalExperience < 100) {
            player.sendSystemMessage(Component.translatable("bucket.icpm.need_xp_source"))
            return
        }
        if (!player.abilities.instabuild) {
            player.giveExperiencePoints(-100)
        }
        level.setBlockAndUpdate(target, content.defaultFluidState().createLegacyBlock())
        level.playSound(null, target, if (content == Fluids.LAVA) SoundEvents.BUCKET_EMPTY_LAVA else SoundEvents.BUCKET_EMPTY,
            SoundSource.BLOCKS, 1.0f, 1.0f)
        fireGameEvent(level, player, GameEvent.FLUID_PLACE, target)
        player.awardStat(Stats.ITEM_USED.get(bucket))

        val metal = metalOf(stack)
        val result = ItemStack(emptyBucketOf(metal))
        player.setItemInHand(hand, result)
        val slot = if (hand == InteractionHand.MAIN_HAND) player.inventory.selected else 40
        player.connection.send(ClientboundContainerSetSlotPacket(-2, 0, slot, result))
    }
}
