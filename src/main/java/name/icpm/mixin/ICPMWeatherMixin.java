package name.icpm.mixin;

import name.icpm.common.ICPMMoonPhase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 血月天气（MITE 移植，infx 开发计划忠实参考）
 *
 * A3 血月雷暴修复：血月日从 tick 6000 起强制雷暴（含雨），持续覆盖整夜
 *    （对齐 MITE World.java:8675）。在 advanceWeatherCycle 之后续期/启动雷暴，
 *    确保不死族白天免烧、全群系降雨（配合 A2 群系绕过）整夜生效。
 *
 * 注：1.21.4+ 原版另含 A1（tickThunder 雷电频率）与 A4（getMoonBrightness 月光亮度表）
 * 两处注入，对应方法在 1.21.1 不存在，已在 1.21.1 移植中按铁律移除：
 *  - A1 雷电频率（nextInt 100000→20000）依赖 ServerLevel.tickThunder，1.21.1 无此方法；
 *  - A4 月光亮度表依赖 ServerLevel.getMoonBrightness，1.21.1 无此方法（1.21.1 月球亮度
 *    由客户端 LevelRenderer 直接按相位计算，无服务端注入点）。两项均降级为 1.21.1 原版行为。
 */
@Mixin(ServerLevel.class)
public abstract class ICPMWeatherMixin {

    /**
     * A3 血月雷暴修复：在自动天气推进之后强制/续期雷暴。
     * 触发窗口：血月日午后（tick%24000 >= 6000）起，直至次日清晨（isBloodMoonNight 覆盖
     * 当日 16000~24000 与次日 0~6000）。仅在主世界生效。
     * 续期条件：当前未雷暴，或雷暴计时即将耗尽（<20 tick），避免每 tick 重置导致
     * 血月结束后仍久打雷。
     */
    @Inject(method = "advanceWeatherCycle", at = @At("RETURN"))
    private void icpm$bloodMoonForceThunder(CallbackInfo ci) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (self.dimension() != Level.OVERWORLD) {
            return;
        }
        // R196：血月日（24 小时周期）才有特殊天气
        if (!ICPMMoonPhase.isBloodMoonDay(self)) {
            return;
        }
        long phase = self.getDayTime() % 24000L;
        ServerLevelData data = (ServerLevelData) self.getLevelData();
        if (phase < 13000L) {
            // 血月日 0~13000 tick：强制雷雨（覆盖整个白天与入夜后 1000 tick）
            // （续期条件：未雷暴或雷暴计时即将耗尽，避免每 tick 重置导致血月结束后仍久打雷）
            if (!self.isThundering() || data.getThunderTime() < 20) {
                self.setWeatherParameters(0, 13000, true, true);
            }
        } else if (self.isRaining() || self.isThundering()) {
            // 深夜（13000~24000）：雨停，血月当空显形（R196 WeatherEvent 到期结束）
            self.setWeatherParameters(1, 0, false, false);
        }
    }
}
