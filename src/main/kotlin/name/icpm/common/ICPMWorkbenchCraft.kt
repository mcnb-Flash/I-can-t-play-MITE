package name.icpm.common

import name.icpm.curse.ICPMCurse
import name.icpm.curse.ICPMCurseManager
import name.icpm.inventory.ICPMWorkbenchMenu
import name.icpm.network.ICPMNetwork
import name.icpm.network.WorkbenchCraftSyncPacket
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraftforge.network.PacketDistributor
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * ICPM 工作台（3x3）合成时序 / 品质 / 等级门控（Forge 1.20.1）。
 *
 * 判决源：R196 `MITEContainerCrafting.java:108`（crafting_ticks >= crafting_period）、
 * `SlotCrafting.java:210-330`（左键开始、右键切换品质、取走时消耗网格与扣经验）、
 * `EntityPlayerSP.java:513-521`（合成周期公式）与 `EntityPlayer.java:2298-2337`（品质与经验花费）。
 *
 * 1.20.1 适配：R196 的客户端驱动计时（EntityClientPlayerMP.crafting_ticks）改为本端
 * 已有的服务端驱动范式（与 [ICPMBackpackCraft] 同源），在 `AbstractContainerMenu.clicked`
 * 的结果槽 HEAD 拦截原版即时合成；进度经 [WorkbenchCraftSyncPacket] 下发客户端绘制。
 * 品质继续使用 1.20.1 既有的 NBT "quality" = byte(ordinal) 口径（QualityItemForgeMixin）。
 */
object ICPMWorkbenchCraft {

    private class Entry(
        val startTick: Long,
        val durationTick: Long,
        val expectedResult: ItemStack,
        val quality: EnumQuality,
        val xpCost: Int
    )

    /** 每玩家进行中的工作台合成状态（服务端） */
    private val STATES: ConcurrentHashMap<UUID, Entry> = ConcurrentHashMap()

    /** R196 EntityPlayerSP.getBenchAndToolsModifier：按工作台等级的阶梯速度加成 */
    fun benchSpeedModifier(tier: Int): Float = when (tier) {
        0, 2 -> 0.2f      // 燧石 / 黑曜石
        1 -> 0.3f         // 铜 / 银 / 金
        3 -> 0.4f         // 铁
        4 -> 0.5f         // 远古金属
        5 -> 0.6f         // 秘银
        6 -> 0.7f         // 艾德曼
        7 -> 0.8f         // 下界合金（1.20.1 新增档位，沿 R196 阶梯外推）
        else -> 0.2f
    }

    /** R196 EntityPlayer.hasFoodEnergy：satiation + nutrition != 0 */
    fun hasFoodEnergy(player: ServerPlayer): Boolean =
        ICPMFoodStats.getSatiation(player) + ICPMFoodStats.getNutrition(player) > 0

    private fun isClumsy(player: ServerPlayer): Boolean =
        ICPMCurseManager.isCursed(player, ICPMCurse.CLUMSINESS, true)

    private fun currentQuality(stack: ItemStack): EnumQuality {
        val tag = stack.tag ?: return EnumQuality.AVERAGE
        return if (tag.contains("quality")) EnumQuality.fromOrdinal(tag.getByte("quality").toInt())
        else EnumQuality.AVERAGE
    }

    private fun gridDifficulty(menu: ICPMWorkbenchMenu): Float {
        val components = (1..9).map { menu.getSlot(it).item }
        return ICPMComponentDifficulty.INSTANCE.sumComponentDifficulty(components)
    }

    /** R196 EntityPlayer.getMinCraftingQuality / getMaxCraftingQuality */
    fun qualityBounds(player: ServerPlayer, menu: ICPMWorkbenchMenu): Pair<EnumQuality, EnumQuality> {
        val level = ICPMExperience.getExperienceLevel(ICPMExperience.getExperience(player))
        val clumsy = isClumsy(player)
        val xp = ICPMExperience.getExperience(player)
        val difficulty = gridDifficulty(menu)
        val multiple = if (clumsy) 2 else 1

        var minOrdinal = ICPMExperience.getMinCraftingQualityOrdinal(
            level, EnumQuality.AVERAGE.ordinal, EnumQuality.WRETCHED.ordinal
        )
        if (clumsy) minOrdinal = (minOrdinal - 2).coerceAtLeast(0)

        val maxOrdinal = ICPMExperience.getMaxCraftingQualityOrdinal(
            xp, difficulty, EnumQuality.LEGENDARY.ordinal,
            EnumQuality.AVERAGE.ordinal, minOrdinal, multiple
        )
        return EnumQuality.fromOrdinal(minOrdinal) to EnumQuality.fromOrdinal(maxOrdinal)
    }

    /** R196 SlotCrafting.tryIncrementCraftingResultIndex：右键结果槽循环可选品质 */
    fun cycleQuality(player: ServerPlayer, menu: ICPMWorkbenchMenu) {
        if (STATES.containsKey(player.uuid)) return
        val resultSlot = menu.getSlot(0)
        val result = resultSlot.item
        if (result.isEmpty) return

        val (minQ, maxQ) = qualityBounds(player, menu)
        if (maxQ.ordinal <= minQ.ordinal) {
            player.displayClientMessage(Component.literal("经验或等级不足，无法提升合成品质"), true)
            return
        }

        val cur = currentQuality(result)
        val next = if (cur.ordinal >= maxQ.ordinal || cur.ordinal < minQ.ordinal) {
            minQ
        } else {
            EnumQuality.fromOrdinal(cur.ordinal + 1)
        }
        val copy = result.copy()
        copy.getOrCreateTag().putByte("quality", next.ordinal.toByte())
        resultSlot.set(copy)
        player.displayClientMessage(
            Component.literal("合成品质: " + next.descriptor + " (" + next.serialName + ")"),
            true
        )
    }

    /** 左键结果槽：开始计时（不立即产出） */
    fun startWorkbenchCraft(player: ServerPlayer, menu: ICPMWorkbenchMenu) {
        val uuid = player.uuid
        if (STATES.containsKey(uuid)) return
        if (!hasFoodEnergy(player)) {
            player.displayClientMessage(Component.literal("饥饿，无法合成"), true)
            return
        }

        val resultSlot = menu.getSlot(0)
        val rawResult = resultSlot.item
        if (rawResult.isEmpty) return

        val quality = currentQuality(rawResult)
        val (minQ, maxQ) = qualityBounds(player, menu)
        if (quality.ordinal < minQ.ordinal || quality.ordinal > maxQ.ordinal) {
            player.displayClientMessage(Component.literal("当前品质不可合成"), true)
            return
        }

        val level = player.level() as ServerLevel
        val difficulty = gridDifficulty(menu)
        val adjustedDifficulty = ICPMExperience.getQualityAdjustedDifficulty(
            difficulty, quality.ordinal, EnumQuality.AVERAGE.ordinal
        )
        val multiple = if (isClumsy(player)) 2 else 1
        val xpCost = if (quality.ordinal > EnumQuality.AVERAGE.ordinal) {
            ICPMExperience.getCraftingExperienceCost(adjustedDifficulty, multiple)
        } else 0
        if (xpCost > 0 && ICPMExperience.getExperience(player) < xpCost) {
            player.displayClientMessage(Component.literal("经验不足，无法合成该品质"), true)
            return
        }

        val xpLevel = ICPMExperience.getExperienceLevel(ICPMExperience.getExperience(player))
        val speed = ICPMExperience.getLevelModifier(xpLevel, ICPMExperience.LevelBonus.CRAFTING) +
            benchSpeedModifier(menu.tier)
        val duration = CraftingTimeHelper.INSTANCE.calculateCraftingTime(quality, difficulty, speed)
        val startTick = level.gameTime

        STATES[uuid] = Entry(startTick, duration.toLong(), rawResult.copy(), quality, xpCost)
        sync(player, true, duration.toLong(), startTick, quality.ordinal)
    }

    /** 完成且再次左键结果槽：校验未改动 → 扣经验 / 消耗网格 / 发放成品 */
    fun takeWorkbenchCraft(player: ServerPlayer, menu: ICPMWorkbenchMenu) {
        val uuid = player.uuid
        val entry = STATES[uuid] ?: return
        val level = player.level() as ServerLevel

        if (!hasFoodEnergy(player)) {
            cancel(player)
            return
        }
        if (level.gameTime - entry.startTick < entry.durationTick) return

        val resultSlot = menu.getSlot(0)
        val currentResult = resultSlot.item
        if (currentResult.isEmpty || !ItemStack.isSameItemSameTags(currentResult, entry.expectedResult)) {
            cancel(player)
            return
        }

        if (entry.xpCost > 0) {
            ICPMExperience.addExperience(player, -entry.xpCost, true, true)
        }

        // R196 SlotCrafting.onPickupFromSlot：3x3 网格每格消耗 1 个
        for (i in 1..9) {
            val slot = menu.getSlot(i)
            val stack = slot.item
            if (!stack.isEmpty) {
                stack.shrink(1)
                slot.set(stack)
            }
        }

        val toGive = entry.expectedResult.copy()
        if (!player.inventory.add(toGive)) {
            player.drop(toGive, false)
        }
        resultSlot.set(ItemStack.EMPTY)
        // 通知菜单按剩余材料重算结果槽
        menu.slotsChanged(menu.getSlot(1).container)
        cancel(player)
    }

    /** 网格被改动或玩家离线：清空进行中的合成 */
    fun cancel(player: ServerPlayer) {
        STATES.remove(player.uuid)
        sync(player, false, 0L, 0L, EnumQuality.AVERAGE.ordinal)
    }

    fun cancelByUuid(uuid: UUID) {
        STATES.remove(uuid)
    }

    fun isActive(uuid: UUID): Boolean = STATES.containsKey(uuid)

    fun sync(player: ServerPlayer, active: Boolean, durationTick: Long, startTick: Long, qualityOrdinal: Int) {
        ICPMNetwork.CHANNEL.send(
            PacketDistributor.PLAYER.with { player },
            WorkbenchCraftSyncPacket(active, durationTick, startTick, qualityOrdinal.toByte())
        )
    }
}
