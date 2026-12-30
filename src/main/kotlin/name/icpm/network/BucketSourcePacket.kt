package name.icpm.network

import name.icpm.item.ICPMBucketRules
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.world.InteractionHand
import net.minecraftforge.network.NetworkEvent
import java.util.function.Supplier

/**
 * R196 "Ctrl+右键 消耗 100 经验放置液体源头"（C→S；Forge 1.20.1）。
 *
 * 客户端按住 Ctrl 使用水 / 岩浆桶时发送；服务端放置源头液块、扣 100 经验并同步手持物品为空桶。
 */
data class BucketSourcePacket(val hand: InteractionHand, val pos: BlockPos, val face: Direction) {

    companion object {
        fun encode(msg: BucketSourcePacket, buf: FriendlyByteBuf) {
            buf.writeEnum(msg.hand)
            buf.writeBlockPos(msg.pos)
            buf.writeEnum(msg.face)
        }

        fun decode(buf: FriendlyByteBuf): BucketSourcePacket =
            BucketSourcePacket(
                buf.readEnum(InteractionHand::class.java),
                buf.readBlockPos(),
                buf.readEnum(Direction::class.java)
            )

        fun handle(msg: BucketSourcePacket, ctxSupplier: Supplier<NetworkEvent.Context>) {
            val ctx = ctxSupplier.get()
            val player = ctx.sender
            ctx.enqueueWork {
                if (player != null) {
                    val stack = player.getItemInHand(msg.hand)
                    ICPMBucketRules.placeSourceAt(player, stack, msg.hand, msg.pos.relative(msg.face))
                }
            }
            ctx.setPacketHandled(true)
        }
    }
}
