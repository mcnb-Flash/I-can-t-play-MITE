package name.icpm.feature.difficulty;

import net.minecraft.server.MinecraftServer;
import net.minecraft.world.EnumDifficulty;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

/**
 * ICPM 难度锁困难（R196 行为：难度锁死为困难且不可降）。
 *
 * 对应 1.20.1 端 {@code ICPMHardDifficultyForgeMixin}（把任何 setDifficulty 调用归一为 HARD）。
 * 1.12.2 没有可归一的注入点（setDifficulty 无返回/参数改写钩子），故改为**每 tick 重新断言**：
 * 任何路径（命令、暂停菜单、其它模组）把难度改掉，下一 tick 立刻被拉回困难。
 */
public class ICPMDifficultyHandler {

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // 1.12.2 的 ServerTickEvent 无 server 字段，需从 FMLCommonHandler 取
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            return;
        }
        if (server.getDifficulty() != EnumDifficulty.HARD) {
            // 1.12.2：setDifficultyForAllWorlds 只改「世界」难度；
            // 而 MinecraftServer.getDifficulty() 读的是 serverProperties 的 difficulty
            // → 专用服务器要额外写属性，否则读回仍是旧值
            server.setDifficultyForAllWorlds(EnumDifficulty.HARD);
            // 注意：绝不能用 `instanceof DedicatedServer` —— 集成服务器（单人）跑在客户端
            // classloader 下，DedicatedServer 是 @SideOnly(SERVER)，instanceof 会触发类加载被
            // SideTransformer 拦截 → NoClassDefFoundError。改用基类方法，分支内才引用子类类型。
            if (server.isDedicatedServer()) {
                net.minecraft.server.dedicated.DedicatedServer ds =
                        (net.minecraft.server.dedicated.DedicatedServer) server;
                ds.setProperty("difficulty", EnumDifficulty.HARD.getId());
                ds.saveProperties();
            }
        }
    }
}
