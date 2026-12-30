package name.icpm.common

import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import org.slf4j.LoggerFactory
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * ICPM 经验机制（移植自 MITE R196 EntityPlayer 的自定义经验体系）
 */
object ICPMExperience {

    private val LOGGER = LoggerFactory.getLogger("ICPM-Exp")

    const val MAX_LEVEL = 200
    const val MIN_LEVEL = -40
    const val MIN_EXPERIENCE = -800

    private val experienceForLevel = IntArray(MAX_LEVEL + 1)

    init {
        var xp = 0
        var increase = 20
        for (level in 1..MAX_LEVEL) {
            increase += 10
            xp += increase
            experienceForLevel[level] = xp
        }
    }

    @JvmStatic
    fun getExperienceRequired(level: Int): Int {
        return if (level < 0) {
            level * 20
        } else if (level > MAX_LEVEL) {
            Int.MAX_VALUE
        } else {
            experienceForLevel[level]
        }
    }

    @JvmStatic
    fun getExperienceLevel(experience: Int): Int {
        if (experience < 0) {
            return maxOf(-((-experience - 1) / 20 + 1), MIN_LEVEL)
        }
        var level = 0
        while (level < MAX_LEVEL && getExperienceRequired(level + 1) <= experience) {
            level++
        }
        return level
    }

    @JvmStatic
    fun getLevelProgress(experience: Int): Float {
        val level = getExperienceLevel(experience)
        val base = getExperienceRequired(level)
        val next = getExperienceRequired(level + 1)
        if (next <= base) return 0f
        return (experience - base).toFloat() / (next - base).coerceAtLeast(1)
    }

    @JvmStatic
    fun getHealthLimit(level: Int): Int {
        return maxOf(minOf(6 + level / 5 * 2, 20), 6)
    }

    enum class LevelBonus {
        HARVESTING, CRAFTING, MELEE_DAMAGE
    }

    @JvmStatic
    fun getMinCraftingQualityOrdinal(level: Int, averageOrdinal: Int, minOrdinal: Int): Int {
        val raw = averageOrdinal + level / 10
        return raw.coerceIn(minOrdinal, averageOrdinal)
    }

    @JvmStatic
    fun getLevelModifier(level: Int, kind: LevelBonus): Float {
        return if (level > 0 && kind == LevelBonus.MELEE_DAMAGE) {
            level * 0.005f
        } else {
            level * 0.02f
        }
    }

    @JvmStatic
    fun getQualityAdjustedDifficulty(difficulty: Float, qualityOrdinal: Int, averageOrdinal: Int): Float {
        val diff = qualityOrdinal - averageOrdinal
        return (difficulty * Math.pow(2.0, diff.toDouble())).toFloat()
    }

    @JvmStatic
    fun getCraftingExperienceCost(qualityAdjustedDifficulty: Float, costMultiplier: Int = 1): Int {
        return Math.round(qualityAdjustedDifficulty / 5.0f) * costMultiplier
    }

    @JvmStatic
    fun getMaxCraftingQualityOrdinal(
        experience: Int,
        difficulty: Float,
        maxQualityOrdinal: Int,
        averageOrdinal: Int,
        minOrdinal: Int,
        costMultiplier: Int = 1
    ): Int {
        if (experience <= 0) {
            return minOrdinal
        }
        for (q in maxQualityOrdinal downTo averageOrdinal + 1) {
            val cost = getCraftingExperienceCost(
                getQualityAdjustedDifficulty(difficulty, q, averageOrdinal), costMultiplier)
            if (cost <= experience) return q
        }
        return minOrdinal
    }

    @JvmStatic
    fun getExperience(player: Player): Int {
        return player.totalExperience
    }

    @JvmStatic
    fun computeRespawnFloor(currentExperience: Int, currentFloor: Int, applyPenalty: Boolean = true): Int {
        if (!applyPenalty) return 0
        return if (currentExperience <= 0) {
            val f = currentExperience - Math.abs(getExperienceRequired(-1))
            if (f < MIN_EXPERIENCE) MIN_EXPERIENCE else f
        } else {
            0
        }
    }

    private val respawnFloorByUuid = ConcurrentHashMap<UUID, Int>()
    private val deathExperienceByUuid = ConcurrentHashMap<UUID, Int>()
    private val deathPenaltyByUuid = ConcurrentHashMap<UUID, Int>()

    @JvmStatic
    fun recordDeath(uuid: UUID, currentExperience: Int, currentFloor: Int, applyPenalty: Boolean = true): Int {
        val newFloor = computeRespawnFloor(currentExperience, currentFloor, applyPenalty)
        respawnFloorByUuid[uuid] = newFloor
        deathExperienceByUuid[uuid] = currentExperience
        deathPenaltyByUuid[uuid] = currentExperience - newFloor
        LOGGER.info("[ICPM-Exp] recordDeath: uuid={} cur={} floorBefore={} newFloor={} penalty={} applyPenalty={}", uuid, currentExperience, currentFloor, newFloor, currentExperience - newFloor, applyPenalty)
        return newFloor
    }

    @JvmStatic
    fun getRespawnFloor(uuid: UUID): Int = respawnFloorByUuid[uuid] ?: 0

    @JvmStatic
    fun setRespawnFloor(uuid: UUID, floor: Int) {
        respawnFloorByUuid[uuid] = floor
    }

    @JvmStatic
    fun getDeathExperience(uuid: UUID): Int = deathExperienceByUuid[uuid] ?: 0

    @JvmStatic
    fun getDeathPenalty(uuid: UUID): Int = deathPenaltyByUuid[uuid] ?: 0

    @JvmStatic
    fun clearDeathState(uuid: UUID) {
        deathExperienceByUuid.remove(uuid)
        deathPenaltyByUuid.remove(uuid)
    }

    @JvmStatic
    fun applyRespawnExperience(player: Player, floor: Int) {
        val before = player.totalExperience
        player.totalExperience = floor
        syncToVanilla(player, floor)
        LOGGER.info("[ICPM-Exp] applyRespawnExperience: uuid={} before={} after={} isServerPlayer={}", player.getUUID(), before, floor, player is ServerPlayer)
    }

    @JvmStatic
    @JvmOverloads
    fun addExperience(player: Player, amount: Int, suppressHealing: Boolean = false, suppressSound: Boolean = false) {
        val levelBefore = getExperienceLevel(player.totalExperience)
        val healthLimitBefore = getHealthLimit(levelBefore)

        var exp = player.totalExperience + amount
        if (exp < MIN_EXPERIENCE) exp = MIN_EXPERIENCE
        player.totalExperience = exp

        val levelAfter = getExperienceLevel(exp)
        val levelChange = levelAfter - levelBefore

        // ===== 血量/饱食上限机制接线（Task #1）=====
        // 先把属性校正到新等级（提升上限 / 降级截断），再处理升级回血，
        // 这样回血不会被旧上限卡住。addExperience 是所有 XP 变化的中央入口，
        // 挂在这里不依赖 FORGE 事件总线是否可靠触发。
        PlayerStatsManager.updatePlayerStats(player)

        if (levelChange < 0) {
            if (player.health > player.maxHealth) player.setHealth(player.maxHealth)
        } else if (levelChange > 0) {
            val healthLimitAfter = getHealthLimit(levelAfter)
            if (healthLimitAfter > healthLimitBefore && !suppressHealing) {
                ICPMHealProgressManager.healAuthorized(player, (healthLimitAfter - healthLimitBefore).toFloat())
            }
            if (!suppressSound) {
                player.playSound(
                    net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP,
                    (if (levelAfter > 30) 1.0f else levelAfter / 30.0f) * 0.75f,
                    1.0f
                )
            }
        }

        syncToVanilla(player, exp)
    }

    @JvmStatic
    fun addExperienceLevels(player: Player, levels: Int) {
        val cur = getExperience(player)
        val target = getExperienceLevel(cur) + levels
        val clampedTarget = target.coerceIn(MIN_LEVEL, MAX_LEVEL)
        val delta = getExperienceRequired(clampedTarget) - cur
        addExperience(player, delta, suppressHealing = true, suppressSound = true)
    }

    @JvmStatic
    fun syncToVanilla(player: Player, experience: Int) {
        val level = getExperienceLevel(experience)
        val progress = getLevelProgress(experience).coerceIn(0f, 1f)
        val displayLevel = maxOf(level, 0)
        player.experienceLevel = displayLevel
        player.experienceProgress = progress
        player.totalExperience = experience
        if (player is ServerPlayer && player.connection != null) {
            // 1.20.1 构造器顺序：(experienceProgress, totalExperience, experienceLevel)；
            // 1.21 为 (progress, level, total)，移植时不能照搬
            player.connection.send(ClientboundSetExperiencePacket(progress, experience, displayLevel))
        }
    }
}
