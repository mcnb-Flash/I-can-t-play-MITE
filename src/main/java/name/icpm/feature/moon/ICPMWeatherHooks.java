package name.icpm.feature.moon;

import net.minecraft.world.WorldServer;

import java.util.Random;

/**
 * ICPM 血月天气（R196 血月雷电概率 ×5）的 ASM 钩子体。
 *
 * 对应 1.20.1/Fabric 端 {@code ICPMWeatherMixin}（@Redirect 注入
 * {@code ServerLevel.tickThunder} 里的 {@code RandomSource.nextInt(100000)}：
 * 血月日时改为 {@code nextInt(20000)} → 雷电概率 ×5）。
 *
 * <p><b>1.12.2 注入点</b>：{@code WorldServer.updateWeather()} 里的
 * {@code java/util/Random.nextInt(I)I}（javap -c 实证该方法内含 {@code ldc 100000}）。
 * 用 CALL_REDIRECT 替换该调用，钩子按 bound 判别（100000 = 雷电判定）。
 */
public final class ICPMWeatherHooks {

    /** R196：原版雷电判定基数 */
    private static final int THUNDER_BOUND = 100000;

    /** R196：血月日雷电判定基数（概率 ×5） */
    private static final int BLOOD_MOON_THUNDER_BOUND = 20000;

    private ICPMWeatherHooks() {
    }

    /**
     * 钩子（CALL_REDIRECT）：{@code (Random 接收者, int bound) -> int}
     *
     * <p>注：{@code updateWeather()} 里可能有多个 {@code nextInt} 调用，
     * 故必须按 bound 判别，只改雷电那一个（与 1.20.1 端做法一致）。
     */
    public static int onRandomInt(Random random, int bound) {
        if (bound == THUNDER_BOUND && random != null) {
            WorldServer world = currentWorld();
            if (world != null && ICPMMoonPhase.isBloodMoon(world)) {
                return random.nextInt(BLOOD_MOON_THUNDER_BOUND);
            }
        }
        return random.nextInt(bound);
    }

    /** 当前正在 tick 的服务端世界（FML 取；血月只在服务端判定） */
    private static WorldServer currentWorld() {
        net.minecraft.server.MinecraftServer server =
                net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            return null;
        }
        for (WorldServer world : server.worlds) {
            if (world != null && world.provider != null && world.provider.getDimension() == 0) {
                return world;
            }
        }
        return null;
    }
}
