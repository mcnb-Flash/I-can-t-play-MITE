package name.icpm.network

import name.icpm.ICPM
import net.minecraft.resources.ResourceLocation
import net.minecraftforge.network.NetworkDirection
import net.minecraftforge.network.simple.SimpleChannel
import java.util.Optional

/**
 * ICPM 网络通道（Forge 1.20.1 SimpleChannel）。
 *
 * 取代 Fabric 的 CustomPacketPayload/ServerPlayNetworking。当前已登记：
 *  - BucketSourcePacket（C→S）：Ctrl+右键桶放液体源头 → ICPMBucketRules.placeSourceAt。
 *  - NutritionSyncPacket（S→C）：营养值同步 → ICPMClientNutrition 客户端缓存。
 *  - InventoryCraftSyncPacket（S→C）：背包 2x2 合成进度 → InventoryCraftClientState。
 *  - WorkbenchCraftSyncPacket（S→C）：工作台 3x3 合成进度 / 品质 → WorkbenchCraftClientState。
 * 其余包（AnvilRename 等）待对应菜单系统移植后再登记。
 */
object ICPMNetwork {

    private const val PROTOCOL = "1"
    private var nextId = 0

    val CHANNEL: SimpleChannel = net.minecraftforge.network.NetworkRegistry.newSimpleChannel(
        ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "main"),
        { PROTOCOL },
        { v -> v == PROTOCOL },
        { v -> v == PROTOCOL }
    )

    fun register() {
        CHANNEL.registerMessage(
            nextId++, BucketSourcePacket::class.java,
            BucketSourcePacket.Companion::encode,
            BucketSourcePacket.Companion::decode,
            BucketSourcePacket.Companion::handle,
            Optional.of(NetworkDirection.PLAY_TO_SERVER)
        )
        CHANNEL.registerMessage(
            nextId++, NutritionSyncPacket::class.java,
            NutritionSyncPacket.Companion::encode,
            NutritionSyncPacket.Companion::decode,
            NutritionSyncPacket.Companion::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        )
        // 背包 2x2 合成进度同步（S→C）→ 客户端 InventoryCraftClientState（进度条绘制）
        CHANNEL.registerMessage(
            nextId++, InventoryCraftSyncPacket::class.java,
            InventoryCraftSyncPacket.Companion::encode,
            InventoryCraftSyncPacket.Companion::decode,
            InventoryCraftSyncPacket.Companion::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        )
        // 工作台 3x3 合成进度 / 品质同步（S→C）→ 客户端 WorkbenchCraftClientState
        CHANNEL.registerMessage(
            nextId++, WorkbenchCraftSyncPacket::class.java,
            WorkbenchCraftSyncPacket.Companion::encode,
            WorkbenchCraftSyncPacket.Companion::decode,
            WorkbenchCraftSyncPacket.Companion::handle,
            Optional.of(NetworkDirection.PLAY_TO_CLIENT)
        )
    }
}
