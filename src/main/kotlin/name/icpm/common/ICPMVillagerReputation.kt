package name.icpm.common

import net.minecraft.world.entity.player.Player
import net.minecraft.nbt.CompoundTag
import java.util.UUID

/**
 * R196 村民声望系统（忠实移植 `Village.playerReputation`）。
 */
object ICPMVillagerReputation {

    const val MIN = -30
    const val MAX = 10
    const val HOSTILE = -15

    private const val KEY = "icpm_village_reputation"

    private val REPUTATION = HashMap<UUID, Int>()

    @JvmStatic
    fun get(uuid: UUID): Int = REPUTATION[uuid] ?: 0

    @JvmStatic
    fun get(player: Player): Int = get(player.uuid)

    @JvmStatic
    fun add(player: Player, delta: Int): Int {
        val v = (get(player) + delta).coerceIn(MIN, MAX)
        REPUTATION[player.uuid] = v
        return v
    }

    @JvmStatic
    fun isHostile(player: Player): Boolean = get(player) <= HOSTILE

    @JvmStatic
    fun onPlayerDisconnect(uuid: UUID) {
        REPUTATION.remove(uuid)
    }

    @JvmStatic
    fun load(player: Player, tag: CompoundTag) {
        REPUTATION[player.uuid] = tag.getInt(KEY).coerceIn(MIN, MAX)
    }

    @JvmStatic
    fun save(player: Player, tag: CompoundTag) {
        tag.putInt(KEY, get(player))
    }
}
