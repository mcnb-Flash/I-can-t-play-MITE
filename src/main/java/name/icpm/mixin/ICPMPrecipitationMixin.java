package name.icpm.mixin;

import name.icpm.common.ICPMMoonPhase;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 血月全群系降雨（MITE 移植，infx 开发计划参考）。
 *
 * A2 血月日全群系降雨：在血月日（主世界）绕过热群系 "无降水" 门控——沙漠/恶地等群系
 * 降水原本为 Biome.Precipitation.NONE，血月日强制改 RAIN。
 *
 * 1.21.4+ 原版用 Level.precipitationAt(BlockPos) 承载该逻辑，本 mod 在 1.21.1 上无此
 * 方法，故改为注入其下游消费者 Level.isRainingAt(BlockPos)（RETURN 处）。isRainingAt
 * 在 1.21.1 内部即用 Biome.getPrecipitationAt 判定降水，且 this 即 Level，可读取血月状态，
 * 因此是等价且更稳妥的注入点。
 *
 * 由此衍生的统一效果（均读同一方法自动跟随）：
 *  - 不死族白天免烧（Level.isRainingAt 基于降水判定，返回 true 时 undead 不燃烧）；
 *  - 作物获水在全群系生效；
 *  - 客户端雨粒子渲染读同一方法，自动跟随。
 *
 * 仅在主世界血月日且世界实际正在下雨时生效（对齐原 precipitationAt 的语义：未下雨时
 * 不会伪造降雨），下界/末地不受影响。
 */
@Mixin(Level.class)
public abstract class ICPMPrecipitationMixin {

    @Inject(method = "isRainingAt", at = @At("RETURN"), cancellable = true)
    private void icpm$bloodMoonAllBiomesRain(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        Level self = (Level) (Object) this;
        if (self.dimension() == Level.OVERWORLD
                && ICPMMoonPhase.isBloodMoonDay(self)
                && self.isRaining()
                && !cir.getReturnValue()) {
            cir.setReturnValue(true);
        }
    }
}
