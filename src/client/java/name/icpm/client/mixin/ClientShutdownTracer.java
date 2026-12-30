package name.icpm.client.mixin;

import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 客户端关闭流程里程碑 tracer。
 * 「保存并退出」走 disconnectWithSavingScreen（显示保存界面）。记录其进出，
 * 配合服务端 ServerShutdownTracer，即可判断卡死在客户端（界面已显示但 disconnect 未完成）
 * 还是服务端（stopServer 未返回）。
 */
@Mixin(Minecraft.class)
public class ClientShutdownTracer {

    private static final Logger LOG = LoggerFactory.getLogger("ICPM-Shutdown");

    /**
     * disconnect(Screen;Z) 是「保存并退出」的真正实现：内部 `while (!integratedServer.isShutdown())
     * runTick(false)` 循环绘制保存界面，直到服务端线程死亡。打点确认渲染线程是否进入/退出该循环。
     * 注：1.21.1 的 disconnect 只接收单个 boolean（save），不存在 1.21.4+ 的 disconnectWithSavingScreen
     * 与 disconnect(Screen;ZZ)，故仅在此方法上打点。
     */
    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("HEAD"))
    private void icpm$disconnectEnter(CallbackInfo ci) {
        LOG.error("[SHUTDOWN] Minecraft.disconnect(Screen,ZZ) ENTER  thread=" + Thread.currentThread().getName());
        Thread w = new Thread(ClientShutdownTracer::icpm$disconnectWatch, "ICPM-DisconnectScreenWatcher");
        w.setDaemon(true);
        icpm$disconnectWatchdog = w;
        w.start();
    }

    @Inject(method = "disconnect(Lnet/minecraft/client/gui/screens/Screen;Z)V", at = @At("TAIL"))
    private void icpm$disconnectExit(CallbackInfo ci) {
        Thread w = icpm$disconnectWatchdog;
        icpm$disconnectWatchdog = null;
        if (w != null) {
            w.interrupt();
        }
        LOG.error("[SHUTDOWN] Minecraft.disconnect(Screen,ZZ) EXIT   thread=" + Thread.currentThread().getName());
    }

    @Unique
    private static Thread icpm$disconnectWatchdog;

    /**
     * 渲染线程看门狗：disconnect(Screen,ZZ) 内 `while (!isShutdown()) runTick(false)` 等待
     * 服务端线程退出；超 8 秒仍未退出即 dump 全线程栈（同时可见 "Server thread" 卡点）。
     */
    @Unique
    private static void icpm$disconnectWatch() {
        try {
            Thread.sleep(8_000L);
        } catch (InterruptedException e) {
            return;
        }
        LOG.error("[SHUTDOWN] disconnect(Screen,ZZ) STALLED > 8s (保存界面不消失)! Dumping all thread stacks...");
        name.icpm.FreezeDetector.dumpThreads(0L, 0L, "Minecraft.disconnect(Screen,ZZ) stalled");
    }
}
