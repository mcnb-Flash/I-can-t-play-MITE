package name.icpm.common

import name.icpm.curse.ICPMCurse
import name.icpm.curse.ICPMCurseManager
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import java.util.HashMap
import java.util.UUID

/**
 * ICPM「世界恶意」配置的运行时引擎（服务端；Forge 1.20.1）。
 *
 * - 技术不佳 poorTechnique（0~4 档）：每档 耐久消耗 ×(1+0.25档)、攻击力与挖掘速度 ×(1-0.25档)，下限 0.25。
 * - 噩梦时代 nightmareEra：每 tick 将主世界 dayTime 锁进夜晚段（13000..24000），天数照常推进；
 *   同步 ICPMMoonPhase 的"每日 80% 血月"开关。
 * - 女巫低吟 witchWhisper 作为独立 MobEffect 由 ICPMCurseManager.syncWhisper 施加（不在本类）。
 */
object ICPMWorldEvil {

    private val NOTIFIED_TECH: MutableMap<UUID, Int> = HashMap()

    /** 技术不佳档位（0~4）。 */
    fun level(): Int = ICPMConfig.poorTechniqueLevel().coerceIn(0, 4)

    /** 耐久损耗倍率 = 1 + 0.25 × 档。 */
    fun durabilityMult(): Float = 1.0f + 0.25f * level()

    /** 攻击力 / 挖掘速度倍率 = max(0.25, 1 - 0.25 × 档)。 */
    fun penaltyFactor(): Float = maxOf(0.25f, 1.0f - 0.25f * level())

    /** 统一耐久扣损层叠：腐蚀性皮肤诅咒 ×2 × 技术不佳(1+0.25档)。 */
    fun layerDurability(player: ServerPlayer, stack: ItemStack, baseCost: Int): Int {
        if (baseCost <= 0) return baseCost
        var mult = durabilityMult()
        if (ICPMCurseManager.isCursed(player, ICPMCurse.EQUIPMENT_DECAYS_FASTER, true)) {
            mult *= 2.0f
        }
        val r = (baseCost * mult).toInt()
        return if (r < 1) 1 else r
    }

    /** END_SERVER_TICK：同步噩梦时代开关 + 夜锁 + 技术不佳档位提示。 */
    fun onServerTick(server: MinecraftServer) {
        val nightmare = ICPMConfig.isNightmareEnabled()
        ICPMMoonPhase.setNightmare(nightmare)

        val lvl = level()
        for (player in server.playerList.players) {
            syncTechniqueMessage(player, lvl)
        }

        if (nightmare) {
            for (level in server.allLevels) {
                if (level.dimension() != Level.OVERWORLD) continue
                val t = level.dayTime % 24000L
                if (t < 13000L) {
                    // 快进到黄昏：白天段被跳过 → 世界始终处于夜晚，天数每 24000 tick 照常 +1
                    level.setDayTime(level.dayTime + (13000L - t))
                }
            }
        }
    }

    /** 玩家登出清理（避免 map 泄漏）。 */
    fun onPlayerDisconnect(player: ServerPlayer) {
        NOTIFIED_TECH.remove(player.uuid)
    }

    private fun syncTechniqueMessage(player: ServerPlayer, lvl: Int) {
        val uuid = player.uuid
        val notified = NOTIFIED_TECH[uuid]
        if (notified != null && notified == lvl) return
        if (lvl > 0) {
            player.sendSystemMessage(Component.translatable("message.icpm.poor_technique_on", 25 * lvl, 25 * lvl))
        } else if (notified != null && notified > 0) {
            player.sendSystemMessage(Component.translatable("message.icpm.poor_technique_off"))
        }
        NOTIFIED_TECH[uuid] = lvl
    }
}
