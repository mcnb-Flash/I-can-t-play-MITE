package name.icpm.net;

import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import name.icpm.feature.mob.ICPMVisionDimmingClient;

/**
 * S→C 增量包的客户端处理器（R196 {@code NetClientHandler.java:931-932}）。
 *
 * <p><b>刻意不引用任何 {@code net.minecraft.client.*} 类</b>：本包在公共
 * {@code preInit} 里注册，专用服务器也会执行 {@code newInstance()}；一旦引用客户端类就会被
 * {@code SideTransformer} 拒绝加载（营养包处理器踩过这个坑）。
 * 所以本地值放进纯静态、无客户端依赖的 {@link ICPMVisionDimmingClient}，
 * 渲染层另由 client proxy 注册事件去读。</p>
 *
 * <p><b>平台承载差异</b>：R196 用客户端主线程调度；这里写的是一个 {@code volatile float}，
 * 网络线程写、渲染线程读，Java 内存模型保证可见性，单字段无复合状态，
 * 不需要额外调度。视觉结果一致。</p>
 */
public class ICPMPacketVisionDimmingHandler
        implements IMessageHandler<ICPMPacketVisionDimming, IMessage> {

    @Override
    public IMessage onMessage(ICPMPacketVisionDimming message, MessageContext ctx) {
        ICPMVisionDimmingClient.receive(message.value);
        return null;
    }
}
