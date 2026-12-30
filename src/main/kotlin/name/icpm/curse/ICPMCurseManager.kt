package name.icpm.curse

import name.icpm.ICPMEffects
import name.icpm.common.ICPMConfig
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.util.HashMap
import java.util.HashSet
import java.util.UUID

/**
 * ICPM 女巫诅咒引擎 —— R196 Curse/WorldServer/EntityPlayer 诅咒机制的服务端移植（Forge 1.20.1）。
 *
 * 架构：诅咒本体是单一 MobEffect [ICPMEffects.WITCH_CURSE]（amplifier = curse.id-1 编码类型），
 * 玩家至多一个普通诅咒（效果槽天然唯一）；女巫低吟是独立效果 [ICPMEffects.WITCH_WHISPER]（可并存）。
 * pending / 元数据（施咒女巫 UUID 等）经 [Player.getPersistentData] 落盘；active 效果本体由原版效果栈持久化。
 */
object ICPMCurseManager {

    class CurseEntry {
        var curse: ICPMCurse? = null
        var witchUuid: UUID? = null
        var realizeAt = -1L
        var realized = false
        var effectKnown = false
    }

    private const val TAG_ID = "icpm_curse_id"
    private const val TAG_WITCH = "icpm_curse_witch"
    private const val TAG_REALIZE_AT = "icpm_curse_realize_at"
    private const val TAG_REALIZED = "icpm_curse_realized"
    private const val TAG_KNOWN = "icpm_curse_known"

    /** 女巫施咒延迟：ICPM 调整为立即诅咒（<=0 即时生效）。R196 原版为 6000 tick。 */
    const val CURSE_DELAY_TICKS = 0

    private val ENTRIES: MutableMap<UUID, CurseEntry> = HashMap()
    private val LEARNED: MutableMap<UUID, MutableSet<Int>> = HashMap()
    private val SESSION_CURSE_NOTIFIED: MutableSet<UUID> = HashSet()

    private fun markLearned(uuid: UUID, curse: ICPMCurse): Boolean =
        LEARNED.computeIfAbsent(uuid) { HashSet() }.add(curse.id)

    // ==================== 查询（效果本体为准） ====================

    fun hasAnyCurse(entity: Entity): Boolean {
        val le = entity as? LivingEntity ?: return false
        return le.hasEffect(ICPMEffects.WITCH_CURSE.get()) || le.hasEffect(ICPMEffects.WITCH_WHISPER.get())
    }

    fun hasRegularCurse(entity: Entity): Boolean =
        entity is LivingEntity && entity.hasEffect(ICPMEffects.WITCH_CURSE.get())

    fun curseSlotFree(player: ServerPlayer): Boolean = !hasRegularCurse(player) && !hasPending(player)

    fun isWhispered(entity: Entity): Boolean =
        entity is LivingEntity && entity.hasEffect(ICPMEffects.WITCH_WHISPER.get())

    fun getWhisperCurse(entity: Entity): ICPMCurse? {
        val le = entity as? LivingEntity ?: return null
        val inst = le.getEffect(ICPMEffects.WITCH_WHISPER.get()) ?: return null
        return ICPMCurse.fromId(inst.amplifier + 1)
    }

    fun isCursed(entity: Entity, curse: ICPMCurse, learnEffect: Boolean): Boolean {
        val le = entity as? LivingEntity ?: return false
        if (le.level().isClientSide) return false
        var hit = false
        val regular = le.getEffect(ICPMEffects.WITCH_CURSE.get())
        if (regular != null && regular.amplifier + 1 == curse.id) hit = true
        if (!hit) {
            val whisper = le.getEffect(ICPMEffects.WITCH_WHISPER.get())
            hit = whisper != null && whisper.amplifier + 1 == curse.id
        }
        if (hit && learnEffect && entity is ServerPlayer && markLearned(entity.uuid, curse)) {
            entity.sendSystemMessage(Component.translatable(curse.descKey()))
        }
        return hit
    }

    fun isCursed(entity: Entity, curse: ICPMCurse): Boolean = isCursed(entity, curse, false)

    fun getActive(entity: Entity): ICPMCurse? {
        val le = entity as? LivingEntity ?: return null
        val inst = le.getEffect(ICPMEffects.WITCH_CURSE.get())
        val regular = if (inst == null) null else ICPMCurse.fromId(inst.amplifier + 1)
        return regular ?: getWhisperCurse(entity)
    }

    fun hasPending(player: ServerPlayer): Boolean {
        val e = getEntry(player) ?: return false
        return !e.realized
    }

    // ==================== 施咒 / realize / 解除 ====================

    fun curse(player: ServerPlayer, witch: Entity?, curse: ICPMCurse, delayTicks: Int) {
        if (witch != null && !witch.isAlive) return
        if (!curseSlotFree(player)) return
        val e = CurseEntry()
        e.curse = curse
        e.witchUuid = witch?.uuid
        e.realizeAt = player.serverLevel().gameTime + maxOf(1, delayTicks)
        e.realized = delayTicks <= 0
        ENTRIES[player.uuid] = e
        persistEntry(player, e)
        if (e.realized) applyRealized(player, e)
    }

    private fun applyRealized(player: ServerPlayer, e: CurseEntry) {
        val curse = e.curse ?: return
        // 无限时长诅咒效果（amplifier = curse.id-1）；showIcon=true 让 HUD 可见
        player.addEffect(MobEffectInstance(ICPMEffects.WITCH_CURSE.get(), -1, curse.id - 1, false, false, true))
        player.sendSystemMessage(Component.translatable("curse.realized", Component.translatable(curse.titleKey())))
        if (markLearned(player.uuid, curse)) {
            player.sendSystemMessage(Component.translatable(curse.descKey()))
        }
        e.effectKnown = true
        persistEntry(player, e)
        if (curse == ICPMCurse.CANNOT_WEAR_ARMOR) dropAllArmor(player)
    }

    fun onServerTick(server: MinecraftServer) {
        for (player in server.playerList.players) {
            val e = getEntry(player)
            if (e != null && !e.realized) {
                if (player.serverLevel().gameTime >= e.realizeAt) {
                    e.realized = true
                    persistEntry(player, e)
                    applyRealized(player, e)
                }
            }
            syncWhisper(player)
            announceActiveCurse(player)
        }
    }

    fun getRegularCurse(entity: Entity): ICPMCurse? {
        val le = entity as? LivingEntity ?: return null
        val inst = le.getEffect(ICPMEffects.WITCH_CURSE.get()) ?: return null
        return ICPMCurse.fromId(inst.amplifier + 1)
    }

    private fun announceActiveCurse(player: ServerPlayer) {
        if (!SESSION_CURSE_NOTIFIED.add(player.uuid)) return
        val regular = getRegularCurse(player)
        val whisper = getWhisperCurse(player)
        if (regular == null && whisper == null) return
        if (regular != null) {
            player.sendSystemMessage(
                Component.translatable(
                    "curse.active.regular",
                    Component.translatable(regular.titleKey()),
                    Component.translatable(regular.descKey())
                )
            )
        }
        if (whisper != null) {
            player.sendSystemMessage(
                Component.translatable(
                    "curse.active.whisper",
                    Component.translatable(whisper.titleKey()),
                    Component.translatable(whisper.descKey())
                )
            )
        }
    }

    private fun syncWhisper(player: ServerPlayer) {
        val enabled = ICPMConfig.isWitchWhisperEnabled()
        val cur = player.getEffect(ICPMEffects.WITCH_WHISPER.get())
        if (enabled) {
            if (cur == null) {
                val curse = ICPMCurse.getRandom(player.random)
                player.addEffect(MobEffectInstance(ICPMEffects.WITCH_WHISPER.get(), -1, curse.id - 1, false, false, true))
                markLearned(player.uuid, curse)
                player.sendSystemMessage(Component.translatable("curse.realized", Component.translatable(curse.titleKey())))
                player.sendSystemMessage(Component.translatable("message.icpm.whisper_curse", Component.translatable(curse.titleKey())))
                if (curse == ICPMCurse.CANNOT_WEAR_ARMOR) dropAllArmor(player)
            }
        } else {
            if (cur != null) player.removeEffect(ICPMEffects.WITCH_WHISPER.get())
        }
    }

    fun lift(player: ServerPlayer) {
        player.removeEffect(ICPMEffects.WITCH_CURSE.get())
        clearEntry(player)
        if (isWhispered(player)) {
            player.sendSystemMessage(Component.translatable("message.icpm.whisper_remains"))
        } else {
            player.sendSystemMessage(Component.translatable("curse.lifted"))
        }
    }

    fun removeForWitch(witch: Entity) {
        if (witch.level().isClientSide) return
        val sl = witch.level() as? ServerLevel ?: return
        val witchUuid = witch.uuid
        val it = ENTRIES.entries.iterator()
        while (it.hasNext()) {
            val en = it.next()
            val e = en.value
            if (e.witchUuid == null || e.witchUuid != witchUuid) continue
            it.remove()
            val p = sl.server.playerList.getPlayer(en.key)
            if (p is ServerPlayer) {
                clearEntry(p)
                p.removeEffect(ICPMEffects.WITCH_CURSE.get())
                p.sendSystemMessage(Component.translatable("curse.lifted"))
            }
        }
    }

    private fun dropAllArmor(player: ServerPlayer) {
        for (slot in EquipmentSlot.values()) {
            if (slot != EquipmentSlot.HEAD && slot != EquipmentSlot.CHEST &&
                slot != EquipmentSlot.LEGS && slot != EquipmentSlot.FEET
            ) continue
            val stack = player.getItemBySlot(slot)
            if (stack.isEmpty) continue
            player.setItemSlot(slot, ItemStack.EMPTY)
            player.drop(stack, false, false)
        }
    }

    // ==================== 持久化（persistentData，随玩家 NBT 自动落盘） ====================

    private fun getEntry(player: Player): CurseEntry? {
        ENTRIES[player.uuid]?.let { return it }
        val data = player.persistentData
        if (!data.contains(TAG_ID)) return null
        val curse = ICPMCurse.fromId(data.getInt(TAG_ID)) ?: return null
        val e = CurseEntry()
        e.curse = curse
        val w = data.getString(TAG_WITCH)
        e.witchUuid = if (w.isEmpty()) null else runCatching { UUID.fromString(w) }.getOrNull()
        e.realizeAt = if (data.contains(TAG_REALIZE_AT)) data.getLong(TAG_REALIZE_AT) else -1L
        e.realized = data.contains(TAG_REALIZED) && data.getInt(TAG_REALIZED) != 0
        e.effectKnown = data.contains(TAG_KNOWN) && data.getInt(TAG_KNOWN) != 0
        if (e.effectKnown) markLearned(player.uuid, curse)
        ENTRIES[player.uuid] = e
        return e
    }

    private fun persistEntry(player: Player, e: CurseEntry) {
        val data = player.persistentData
        data.putInt(TAG_ID, e.curse?.id ?: 0)
        data.putString(TAG_WITCH, e.witchUuid?.toString() ?: "")
        data.putLong(TAG_REALIZE_AT, e.realizeAt)
        data.putInt(TAG_REALIZED, if (e.realized) 1 else 0)
        data.putInt(TAG_KNOWN, if (e.effectKnown) 1 else 0)
    }

    private fun clearEntry(player: Player) {
        ENTRIES.remove(player.uuid)
        val data = player.persistentData
        data.remove(TAG_ID)
        data.remove(TAG_WITCH)
        data.remove(TAG_REALIZE_AT)
        data.remove(TAG_REALIZED)
        data.remove(TAG_KNOWN)
    }

    /** 保留的存档桥接（外部若经 Forge 玩家数据事件调用）；键与 persistentData 一致。 */
    fun save(player: Player, tag: CompoundTag) {
        if (player.level().isClientSide) return
        val e = ENTRIES[player.uuid] ?: return
        tag.putInt(TAG_ID, e.curse?.id ?: 0)
        tag.putString(TAG_WITCH, e.witchUuid?.toString() ?: "")
        tag.putLong(TAG_REALIZE_AT, e.realizeAt)
        tag.putInt(TAG_REALIZED, if (e.realized) 1 else 0)
        tag.putInt(TAG_KNOWN, if (e.effectKnown) 1 else 0)
    }

    fun load(player: Player, tag: CompoundTag) {
        if (player.level().isClientSide) return
        if (!tag.contains(TAG_ID)) return
        val curse = ICPMCurse.fromId(tag.getInt(TAG_ID)) ?: return
        val e = CurseEntry()
        e.curse = curse
        val w = if (tag.contains(TAG_WITCH)) tag.getString(TAG_WITCH) else ""
        e.witchUuid = if (w.isEmpty()) null else runCatching { UUID.fromString(w) }.getOrNull()
        e.realizeAt = if (tag.contains(TAG_REALIZE_AT)) tag.getLong(TAG_REALIZE_AT) else -1L
        e.realized = tag.contains(TAG_REALIZED) && tag.getInt(TAG_REALIZED) != 0
        e.effectKnown = tag.contains(TAG_KNOWN) && tag.getInt(TAG_KNOWN) != 0
        if (e.effectKnown) markLearned(player.uuid, curse)
        ENTRIES[player.uuid] = e
    }
}
