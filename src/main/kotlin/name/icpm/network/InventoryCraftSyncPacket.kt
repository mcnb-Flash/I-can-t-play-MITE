package name.icpm.network

import net.minecraft.network.FriendlyByteBuf
import net.minecraftforge.network.NetworkEvent
import java.util.function.Supplier

/**
 * 背包 2x2 合成进度同步（S→C；Forge 1.20.1）。
 *
 * 忠实移植 Fabric `InventoryCraftSyncPacket`（Fabric 用 CustomPacketPayload + ServerPlayNetworking，
 * 此处改用 Forge SimpleChannel）。
 *
 * 进度条完全基于客户端游戏刻计算：客户端收到 active 包时以**客户端当前游戏刻**作为起点，
 * 避免直接复用服务端 startTick（两端游戏刻不同步会导致进度条错乱）——故本包携带的
 * startTick 仅作诊断用，客户端不直接采用。
 */
data class InventoryCraftSyncPacket(val active: Boolean, val durationTick: Long, val startTick: Long) {

    companion object {
        fun encode(msg: InventoryCraftSyncPacket, buf: FriendlyByteBuf) {
            buf.writeBoolean(msg.active)
            buf.writeVarLong(msg.durationTick)
            buf.writeVarLong(msg.startTick)
        }

        fun decode(buf: FriendlyByteBuf): InventoryCraftSyncPacket =
            InventoryCraftSyncPacket(buf.readBoolean(), buf.readVarLong(), buf.readVarLong())

        fun handle(msg: InventoryCraftSyncPacket, ctxSupplier: Supplier<NetworkEvent.Context>) {
            val ctx = ctxSupplier.get()
            ctx.enqueueWork {
                name.icpm.client.InventoryCraftClientState.onSync(msg)
            }
            ctx.setPacketHandled(true)
        }
    }
}
