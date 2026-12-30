package name.icpm.common

import net.minecraft.world.entity.LivingEntity
import java.util.UUID

/**
 * ICPM 回血进度管理器
 */
object ICPMHealProgressManager {
    private const val BASE_TICKS_PER_HEAL = 1280.0f
    private const val SLEEP_MULTIPLIER = 8.0f

    private val progressMap = mutableMapOf<UUID, Float>()

    @Volatile
    private var mitHealing = false

    @JvmStatic
    fun isMitHealing(): Boolean = mitHealing

    @JvmStatic
    fun healAuthorized(entity: LivingEntity, amount: Float) {
        beginHealing()
        try {
            entity.heal(amount)
        } finally {
            endHealing()
        }
    }

    @JvmStatic
    fun addTickProgress(playerId: UUID, isSleeping: Boolean): Float {
        val add = if (isSleeping) SLEEP_MULTIPLIER / BASE_TICKS_PER_HEAL else 1.0f / BASE_TICKS_PER_HEAL
        val current = progressMap.getOrDefault(playerId, 0.0f)
        var next = current + add
        if (next >= 1.0f) {
            next -= 1.0f
            progressMap.put(playerId, next)
            return 1.0f
        } else {
            progressMap.put(playerId, next)
            return 0.0f
        }
    }

    @JvmStatic
    fun resetProgress(playerId: UUID) {
        progressMap.put(playerId, 0.0f)
    }

    @JvmStatic
    fun beginHealing() {
        mitHealing = true
    }

    @JvmStatic
    fun endHealing() {
        mitHealing = false
    }

    @JvmStatic
    fun removeProgress(playerId: UUID) {
        progressMap.remove(playerId)
    }
}
