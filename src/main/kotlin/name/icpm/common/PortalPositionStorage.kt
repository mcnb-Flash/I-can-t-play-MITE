package name.icpm.common

import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerPlayer

/**
 * ICPM 传送门位置记忆（Forge 1.20.1）。
 *
 * 1.21.1 用 PlayerMixin 的 addAdditionalSaveData/readAdditionalSaveData 落盘；
 * 1.20.1 直接用 [net.minecraft.world.entity.Entity.getPersistentData]（Entity 自带、随玩家 NBT 自动落盘），
 * 无需 mixin。
 */
object PortalPositionStorage {

    fun saveOverworldPosition(player: ServerPlayer, x: Int, y: Int, z: Int) {
        val tag: CompoundTag = player.persistentData
        tag.putInt("icpm_overworld_x", x)
        tag.putInt("icpm_overworld_y", y)
        tag.putInt("icpm_overworld_z", z)
    }

    fun getOverworldPosition(player: ServerPlayer): IntArray? {
        val tag = player.persistentData
        if (!tag.contains("icpm_overworld_x")) return null
        return intArrayOf(
            tag.getInt("icpm_overworld_x"),
            tag.getInt("icpm_overworld_y"),
            tag.getInt("icpm_overworld_z")
        )
    }

    fun saveUnderworldPosition(player: ServerPlayer, x: Int, y: Int, z: Int) {
        val tag: CompoundTag = player.persistentData
        tag.putInt("icpm_underworld_x", x)
        tag.putInt("icpm_underworld_y", y)
        tag.putInt("icpm_underworld_z", z)
    }

    fun getUnderworldPosition(player: ServerPlayer): IntArray? {
        val tag = player.persistentData
        if (!tag.contains("icpm_underworld_x")) return null
        return intArrayOf(
            tag.getInt("icpm_underworld_x"),
            tag.getInt("icpm_underworld_y"),
            tag.getInt("icpm_underworld_z")
        )
    }
}
