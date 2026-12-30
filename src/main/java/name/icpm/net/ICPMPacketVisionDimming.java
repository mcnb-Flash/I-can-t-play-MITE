package name.icpm.net;

import io.netty.buffer.ByteBuf;

import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

/**
 * 服务端 → 客户端：vision_dimming 的一次增量。
 *
 * <p>R196 判决源 {@code EntityPlayerMP.java:860-865}：每 tick 若 {@code vision_dimming > 0}，
 * 就随 {@code Packet8UpdateHealth} 把当前值发给客户端，发完立刻把服务端字段清零；
 * 客户端 {@code NetClientHandler.java:931-932} 只在收到的值大于本地值时覆盖。
 * 1.12.2 的 {@code SPacketUpdateHealth} 没有这个字段，故自建一个只带 float 的包，
 * 不改动原版血量包，避免影响其他模组。</p>
 */
public class ICPMPacketVisionDimming implements IMessage {

    public float value;

    public ICPMPacketVisionDimming() {
    }

    public ICPMPacketVisionDimming(float value) {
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
