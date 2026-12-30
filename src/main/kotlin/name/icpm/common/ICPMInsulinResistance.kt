package name.icpm.common

import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import java.util.HashMap
import java.util.Map
import java.util.UUID

/**
 * ICPM 胰岛素抵抗 / 糖尿病 —— R196 EntityPlayerMP.setInsulinResistance / addInsulinResistance /
 * decrementInsulinResistance 忠实移植（Forge 1.20.1）。
 *
 * 要点：
 *  - 状态 = insulin_resistance（int，0..192000）+ 等级(mild/moderate/severe)；进食高糖累加，每 tick −1 代谢。
 *  - 阈值定级：≥48000 轻度 / ≥96000 中度 / ≥144000 重度；升级只升不降、降档单步、归零痊愈。
 *  - 副作用：抵抗期吃高糖 → 立即中恶心 400t（强度=等级 ordinal）；重度额外中毒；中度以上饱食收益按 sugar/1000 打折。
 *
 * 存储：服务端在线表 + 玩家 NBT（随 persistentData 落盘，经 save/load 挂钩）。
 */
object ICPMInsulinResistance {

    const val CAP = 192000
    const val MILD = 48000
    const val MODERATE = 96000
    const val SEVERE = 144000

    private const val L_NONE = 0
    private const val L_MILD = 1
    private const val L_MODERATE = 2
    private const val L_SEVERE = 3

    private const val TAG_VALUE = "IcpmInsulinResistance"
    private const val TAG_LEVEL = "IcpmInsulinLevel"

    /** 服务端在线表：玩家 UUID → {resistance, level} */
    private val STATE: MutableMap<UUID, IntArray> = HashMap()

    // ==================== 查询 ====================

    fun getResistance(player: Player): Int = STATE[player.uuid]?.get(0) ?: 0

    fun isInsulinResistant(player: Player): Boolean = STATE[player.uuid]?.get(1)?.let { it > L_NONE } ?: false

    fun level(player: Player): Int = STATE[player.uuid]?.get(1) ?: L_NONE

    private fun levelFromValue(v: Int): Int = when {
        v >= SEVERE -> L_SEVERE
        v >= MODERATE -> L_MODERATE
        v >= MILD -> L_MILD
        else -> L_NONE
    }

    /** R196 等级平移规则；notifier 非空且等级上升时发送提示。 */
    private fun applyValue(uuid: UUID, value: Int, notifier: ServerPlayer?) {
        val v = value.coerceIn(0, CAP)
        val s = STATE.computeIfAbsent(uuid) { intArrayOf(0, L_NONE) }
        val oldLevel = s[1]
        val newLevel = if (v == 0) {
            L_NONE
        } else {
            val fromValue = levelFromValue(v)
            when {
                fromValue == L_NONE -> if (oldLevel == L_NONE) L_NONE else L_MILD // 跌破轻度阈值仍保留轻度
                oldLevel == L_NONE -> fromValue
                oldLevel < fromValue -> fromValue // 升级
                oldLevel > fromValue -> if (fromValue == L_SEVERE) L_SEVERE else fromValue + 1 // 降档单步
                else -> oldLevel
            }
        }
        s[0] = v
        s[1] = newLevel
        if (notifier != null && newLevel > oldLevel) {
            notifier.sendSystemMessage(Component.translatable("insulin.level.$newLevel"))
        }
    }

    // ==================== 进食（R196 addFoodValue → addInsulinResistance） ====================

    fun onFoodEaten(player: Player, stack: ItemStack) {
        if (player.level().isClientSide) return
        val sp = player as? ServerPlayer ?: return
        val ir = InsulinFoods.insulinResponse(stack)
        if (ir <= 0) return
        applyValue(player.uuid, getResistance(player) + ir, sp)
        if (isInsulinResistant(player)) {
            val lvl = level(player)
            sp.addEffect(MobEffectInstance(MobEffects.CONFUSION, 400, lvl - 1, false, true, true))
            if (lvl == L_SEVERE) {
                val poisonTicks = maxOf((ir / 48.0f).toInt(), 100)
                sp.addEffect(MobEffectInstance(MobEffects.POISON, poisonTicks, 0, false, true, true))
            }
            if (lvl >= L_MODERATE) {
                val sugar = InsulinFoods.sugarOf(stack)
                val discount = if (sugar < 1000) 1 else sugar / 1000
                val cur = ICPMFoodStats.getSatiation(sp)
                if (cur > 0) {
                    ICPMFoodStats.addSatiation(sp, -minOf(discount, cur))
                }
            }
        }
    }

    /** 每 tick 自然代谢（R196 decrementInsulinResistance，每 tick −1）。 */
    fun onServerTick(server: MinecraftServer) {
        for (player in server.playerList.players) {
            val v = getResistance(player)
            if (v > 0 && !player.abilities.instabuild) {
                applyValue(player.uuid, v - 1, null)
            }
        }
    }

    // ==================== NBT（随玩家存档，R196 同键语义） ====================

    fun save(player: Player, tag: CompoundTag) {
        if (player.level().isClientSide) return
        val s = STATE[player.uuid] ?: return
        tag.putInt(TAG_VALUE, s[0])
        tag.putInt(TAG_LEVEL, s[1])
    }

    fun load(player: Player, tag: CompoundTag) {
        if (player.level().isClientSide) return
        val v = if (tag.contains(TAG_VALUE)) tag.getInt(TAG_VALUE) else 0
        val lvl = if (tag.contains(TAG_LEVEL)) tag.getInt(TAG_LEVEL) else 0
        STATE[player.uuid] = intArrayOf(v.coerceIn(0, CAP), lvl.coerceIn(0, 3))
    }
}
