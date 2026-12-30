package name.icpm.net;

import io.netty.buffer.ByteBuf;

import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * 客户端 → 服务端：上报客户端当前的 vision_dimming。
 *
 * <p>R196 判决源 {@code EntityClientPlayerMP.java:159-160}：客户端每 10 tick
 * （{@code ticksExisted % 10 == 0}）且本地值 &gt; 0 时，用
 * {@code Packet85SimpleSignal(EnumSignal.vision_dimming_to_server)} 把值上报；
 * 服务端 {@code NetServerHandler.java:1126-1127} 收到后写进
 * {@code EntityPlayerMP.vision_dimming_on_client}，小于 0.2 归零；
 * {@code EntityPlayerMP.java:371-372} 在该值 ≥ 0.2 时写入玩家 NBT，
 * {@code :319-320} 下次登录读回来 —— 这是「被暗影/夜翼打瞎」跨会话保持的机制。</p>
 */
public class ICPMPacketVisionDimmingReport implements IMessage {

    public float value;

    public ICPMPacketVisionDimmingReport() {
    }

    public ICPMPacketVisionDimmingReport(float value) {
        this.value = value;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.value = buf.readFloat();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeFloat(this.value);
    }
}
