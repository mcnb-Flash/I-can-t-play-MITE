package name.icpm.network

import net.minecraft.network.FriendlyByteBuf
import net.minecraftforge.network.NetworkEvent
import java.util.function.Supplier

/**
 * 营养值同步（S→C；Forge 1.20.1）。服务端 → 客户端缓存 [ICPMClientNutrition]（GUI 显示层读取）。
 */
data class NutritionSyncPacket(val protein: Int, val essentialFats: Int, val phytonutrients: Int) {

    companion object {
        fun encode(msg: NutritionSyncPacket, buf: FriendlyByteBuf) {
            buf.writeVarInt(msg.protein)
            buf.writeVarInt(msg.essentialFats)
            buf.writeVarInt(msg.phytonutrients)
        }

        fun decode(buf: FriendlyByteBuf): NutritionSyncPacket =
            NutritionSyncPacket(buf.readVarInt(), buf.readVarInt(), buf.readVarInt())

        fun handle(msg: NutritionSyncPacket, ctxSupplier: Supplier<NetworkEvent.Context>) {
            val ctx = ctxSupplier.get()
            ctx.enqueueWork {
                ICPMClientNutrition.set(msg.protein, msg.essentialFats, msg.phytonutrients)
            }
            ctx.setPacketHandled(true)
        }
    }
}
