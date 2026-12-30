package name.icpm.feature.mob;

import name.icpm.net.ICPMNetwork;
import name.icpm.net.ICPMPacketVisionDimmingReport;

/**
 * R196 客户端侧的 {@code EntityPlayer.vision_dimming} 本地副本。
 *
 * <p><b>判决源</b>：</p>
 * <ul>
 *   <li>{@code NetClientHandler.java:931-932}：收到 {@code Packet8UpdateHealth} 时
 *       {@code if (mc.thePlayer.vision_dimming < packet.vision_dimming) mc.thePlayer.vision_dimming = packet.vision_dimming;}
 *       —— <b>取更大值，不是累加</b>；</li>
 *   <li>{@code EntityPlayer.java:709}：客户端自己每 tick 衰减 0.01，
 *       &lt;0.01 归零、&gt;2.0 截到 2.0；</li>
 *   <li>{@code EntityClientPlayerMP.java:159-160}：每 10 tick 且值 &gt; 0 时上报给服务端；</li>
 *   <li>{@code GuiIngame.java:142-143}：渲染时按 {@code value - partialTicks*0.01} 插值，
 *       再钳到 0.9。</li>
 * </ul>
 *
 * <p><b>刻意不引用 {@code net.minecraft.client.*}</b>：本类会被服务端加载
 * （网络 handler 与 {@code ICPMMobEvents} 都引用它）。渲染层在
 * {@code name.icpm.client.ICPMVisionDimHud} 单独注册。</p>
 */
public final class ICPMVisionDimmingClient {

    /** volatile：网络线程写、渲染线程读。 */
    private static volatile float value;
    private static int ticks;

    private ICPMVisionDimmingClient() {
    }

    /** R196 {@code NetClientHandler.java:931-932}：只在收到的值更大时覆盖。 */
    public static void receive(float incoming) {
        float v = incoming > ICPMVisionDimming.FIELD_MAX
                ? ICPMVisionDimming.FIELD_MAX : incoming;
        if (value < v) {
            value = v;
        }
    }

    public static float get() {
        return value;
    }

    /** 切换世界 / 重新进世界时清零（R196 的客户端字段随玩家对象重建）。 */
    public static void reset() {
        value = 0.0F;
        ticks = 0;
    }

    /**
     * 每 tick 调用一次，只在客户端。
     * 顺序照 R196：先按 {@code EntityPlayer.onUpdate} 衰减，再按
     * {@code EntityClientPlayerMP.onUpdate} 的 10 tick 门上报。
     */
    public static void tick() {
        if (value > 0.0F) {
            float v = value > ICPMVisionDimming.FIELD_MAX
                    ? ICPMVisionDimming.FIELD_MAX : value - 0.01F;
            value = v < 0.01F ? 0.0F : v;
        }
        ++ticks;
        if (ticks % 10 == 0 && value > 0.0F) {
            ICPMNetwork.CHANNEL.sendToServer(new ICPMPacketVisionDimmingReport(value));
        }
    }
}
