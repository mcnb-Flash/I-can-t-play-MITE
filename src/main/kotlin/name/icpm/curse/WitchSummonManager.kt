package name.icpm.curse

import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.animal.Wolf
import net.minecraft.world.entity.monster.Witch
import java.util.HashMap
import java.util.UUID

/**
 * R196 女巫召狼（EntityWitch.onLivingUpdate + summonWolves）忠实移植（Forge 1.20.1）。
 *
 * 每只女巫一生最多召唤一次狼群：被玩家打伤 → 60 tick（3 秒）后在伤害者附近刷新 1-3 只敌意狼。
 * 1.20.1 无 setWitchAlly；用 setLastHurtByMob + setTarget + setPersistenceRequired 使狼进入敌对追击态并保活。
 */
object WitchSummonManager {

    private class Pending {
        var witchUuid: UUID? = null
        var targetUuid: UUID? = null
        var spawnAtGameTime = 0L
    }

    private val PENDING: MutableMap<UUID, Pending> = HashMap()
    private val HAS_SUMMONED: MutableMap<UUID, Boolean> = HashMap()

    /** 女巫被玩家打伤时登记；已登记 / 已召唤过则忽略。 */
    fun onWitchHurtByPlayer(witch: Witch, player: ServerPlayer) {
        val id = witch.uuid
        if (HAS_SUMMONED.containsKey(id) || PENDING.containsKey(id)) return
        val p = Pending()
        p.witchUuid = id
        p.targetUuid = player.uuid
        p.spawnAtGameTime = player.serverLevel().gameTime + 60L // R196 60 tick
        PENDING[id] = p
    }

    /** 每服务端 tick 处理倒计时。 */
    fun onServerTick(server: MinecraftServer) {
        val it = PENDING.entries.iterator()
        while (it.hasNext()) {
            val p = it.next().value
            val target = server.playerList.getPlayer(p.targetUuid)
            if (target == null || !target.level().isLoaded(target.blockPosition())) {
                it.remove()
                HAS_SUMMONED[p.witchUuid!!] = true // 尝试一次即记（成败都算）
                continue
            }
            if (target.serverLevel().gameTime < p.spawnAtGameTime) continue
            it.remove()
            HAS_SUMMONED[p.witchUuid!!] = true
            summonWolvesNear(target.serverLevel(), target)
        }
    }

    /** 女巫死亡清理登记。 */
    fun onWitchRemoved(witch: Witch) {
        val id = witch.uuid
        PENDING.remove(id)
        HAS_SUMMONED.remove(id)
    }

    private fun summonWolvesNear(level: ServerLevel, target: ServerPlayer) {
        val maxWolves = 1 + level.random.nextInt(3) // 1..3
        var spawned = 0
        var attempts = 0
        while (attempts < 16 && spawned < maxWolves) {
            attempts++
            val angle = level.random.nextDouble() * Math.PI * 2.0
            val dist = 8.0 + level.random.nextDouble() * 8.0
            val x = target.x + Math.cos(angle) * dist
            val z = target.z + Math.sin(angle) * dist
            val y = target.y
            val wolf = EntityType.WOLF.create(level) ?: continue
            wolf.teleportTo(x, y, z)
            if (!level.noCollision(wolf) || level.containsAnyLiquid(wolf.boundingBox)) continue
            wolf.setPersistenceRequired()
            wolf.setLastHurtByMob(target)
            wolf.setTarget(target)
            level.addFreshEntity(wolf)
            spawned++
        }
    }
}
