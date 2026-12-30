package name.icpm.net;

import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;

/**
 * 本模组的网络通道。
 *
 * <p>包一览：</p>
 * <ul>
 *   <li>id=0 营养账本同步（R196 {@code Packet85SimpleSignal(EnumSignal.malnourished)}，
 *       {@code EntityPlayerMP.java:676}），只在客户端注册；</li>
 *   <li>id=1 vision_dimming 服务端增量 → 客户端（R196 {@code Packet8UpdateHealth} 捎带，
 *       {@code EntityPlayerMP.java:860-865}）；</li>
 *   <li>id=2 vision_dimming 客户端上报 → 服务端（R196
 *       {@code Packet85SimpleSignal(EnumSignal.vision_dimming_to_server)}，
 *       {@code EntityClientPlayerMP.java:159-160}）。</li>
 * </ul>
 */
public final class ICPMNetwork {

    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel("icpm");

    private ICPMNetwork() {
    }

    /**
     * 仅在客户端调用。服务端不能注册：{@code ICPMPacketFoodSyncHandler} 引用 {@code Minecraft}，
     * 在专用服务器上会触发 {@code SideTransformer} 拒绝加载。
     */
    public static void registerClientPackets() {
        CHANNEL.registerMessage(name.icpm.client.ICPMPacketFoodSyncHandler.class, ICPMPacketFoodSync.class, 0, Side.CLIENT);
    }

    /**
     * 两端都要调用（{@code preInit}）。
     *
     * <p>vision_dimming 的两个 handler 刻意不引用 {@code net.minecraft.client.*}，
     * 所以专用服务器执行 {@code registerMessage} 的 {@code newInstance()} 不会崩；
     * 服务端发 id=1 时两端都已有 discriminator，客户端发 id=2 时同理。</p>
     */
    public static void registerCommonPackets() {
        CHANNEL.registerMessage(ICPMPacketVisionDimmingHandler.class,
                ICPMPacketVisionDimming.class, 1, Side.CLIENT);
        CHANNEL.registerMessage(ICPMPacketVisionDimmingReportHandler.class,
                ICPMPacketVisionDimmingReport.class, 2, Side.SERVER);
    }
}
