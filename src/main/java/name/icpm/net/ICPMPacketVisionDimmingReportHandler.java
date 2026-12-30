package name.icpm.net;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import name.icpm.feature.mob.ICPMVisionDimming;

/**
 * C→S 上报包的服务端处理器（R196 {@code NetServerHandler.java:1126-1127} +
 * {@code EntityPlayerMP.java:371-372}）。
 *
 * <p>只引用服务端类，不引用 {@code net.minecraft.client.*}，可在公共 preInit 注册。</p>
 */
public class ICPMPacketVisionDimmingReportHandler
        implements IMessageHandler<ICPMPacketVisionDimmingReport, IMessage> {

    @Override
    public IMessage onMessage(ICPMPacketVisionDimmingReport message, MessageContext ctx) {
        EntityPlayerMP player = ctx.getServerHandler().player;
        float value = message.value;
        FMLCommonHandler.instance().getMinecraftServerInstance().addScheduledTask(() -> {
            ICPMVisionDimming.applyClientReport(player, value);
        });
        return null;
    }
}
