package name.icpm.network

import net.minecraft.network.FriendlyByteBuf
import net.minecraftforge.network.NetworkEvent
import java.util.function.Supplier

/**
 * ICPM 工作台（3x3）合成进度同步（S→C；Forge 1.20.1）。
 *
 * 与背包 2x2 的 [InventoryCraftSyncPacket] 分离：工作台与背包可能同时持有独立合成进度，
 * 共用客户端状态会互相覆盖。客户端以收到包时的本地游戏刻为进度起点，
 * 避免两端游戏刻不同步；startTick 仅作诊断。qualityOrdinal 用于 GUI 显示当前选中品质。
 */
data class WorkbenchCraftSyncPacket(
    val active: Boolean,
    val durationTick: Long,
    val startTick: Long,
    val qualityOrdinal: Byte
) {

    companion object {
        fun encode(msg: WorkbenchCraftSyncPacket, buf: FriendlyByteBuf) {
            buf.writeBoolean(msg.active)
            buf.writeVarLong(msg.durationTick)
            buf.writeVarLong(msg.startTick)
            buf.writeByte(msg.qualityOrdinal.toInt())
        }

        fun decode(buf: FriendlyByteBuf): WorkbenchCraftSyncPacket =
            WorkbenchCraftSyncPacket(
                buf.readBoolean(),
                buf.readVarLong(),
                buf.readVarLong(),
                buf.readByte()
            )

        fun handle(msg: WorkbenchCraftSyncPacket, ctxSupplier: Supplier<NetworkEvent.Context>) {
            val ctx = ctxSupplier.get()
            ctx.enqueueWork {
                name.icpm.client.WorkbenchCraftClientState.onSync(msg)
            }
            ctx.setPacketHandled(true)
        }
    }
}
