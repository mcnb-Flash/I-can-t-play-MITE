package name.icpm.common

import net.minecraft.world.item.ItemStack
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 背包 2x2 合成栏的每玩家合成状态（服务端；Forge 1.20.1）。
 *
 * 复刻 R196 背包合成时间机制：记录开始游戏刻 startTick、总时长 durationTick、
 * 开始时配方结果 expectedResult（取走时校验网格未被改动，防白嫖）。
 */
object ICPMInventoryCraftingState {

    private class Entry(val startTick: Long, val durationTick: Long, val expectedResult: ItemStack)

    private val STATES: ConcurrentHashMap<UUID, Entry> = ConcurrentHashMap()

    /** 开始一次背包合成 */
    fun start(uuid: UUID, startTick: Long, durationTick: Long, expectedResult: ItemStack) {
        STATES[uuid] = Entry(startTick, durationTick, expectedResult.copy())
    }

    fun isActive(uuid: UUID): Boolean = STATES.containsKey(uuid)

    /** 是否已到可取出时间 */
    fun isComplete(uuid: UUID, currentTick: Long): Boolean {
        val e = STATES[uuid] ?: return false
        return (currentTick - e.startTick) >= e.durationTick
    }

    /** 当前进度 0.0 ~ 1.0 */
    fun getProgress(uuid: UUID, currentTick: Long): Float {
        val e = STATES[uuid] ?: return 0f
        if (e.durationTick <= 0) return 0f
        return minOf(1.0f, (currentTick - e.startTick).toFloat() / e.durationTick.toFloat())
    }

    fun getDurationTick(uuid: UUID): Long = STATES[uuid]?.durationTick ?: 0

    fun getStartTick(uuid: UUID): Long = STATES[uuid]?.startTick ?: 0

    /** 开始时的配方结果（取走校验用） */
    fun getExpectedResult(uuid: UUID): ItemStack = STATES[uuid]?.expectedResult ?: ItemStack.EMPTY

    fun clear(uuid: UUID) {
        STATES.remove(uuid)
    }
}
