package name.icpm.entity.ai

import net.minecraft.world.entity.monster.Zombie
import java.util.WeakHashMap

/**
 * 僵尸 MITE 状态表（R196 is_smart / leader；与 LivestockState 同范式，WeakHashMap 跨类共享）。
 * 由 ZombieMiteMixin 在 finalizeSpawn / 受玩家伤害时写入，供各 AI Goal 读取。实体重建即重置。
 */
object ZombieMiteState {

    private val MAP = WeakHashMap<Zombie, Entry>()

    fun get(zombie: Zombie): Entry = MAP.computeIfAbsent(zombie) { Entry() }

    /** 僵尸移除时清理。 */
    fun clear(zombie: Zombie) {
        MAP.remove(zombie)
    }

    class Entry {
        /** 聪明：1/8 天生概率，或受玩家伤害后置 true。聪明僵尸会挖开路上的方块。 */
        var smart = false

        /** 首领：随区块张力概率成为首领，获得额外最大生命与增援。 */
        var leader = false
    }
}
