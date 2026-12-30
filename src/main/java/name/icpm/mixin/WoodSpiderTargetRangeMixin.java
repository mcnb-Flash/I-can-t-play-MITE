package name.icpm.mixin;

import name.icpm.entity.monster.BlackWidowEntity;
import name.icpm.entity.monster.WoodSpiderEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 {@code EntityWoodSpider.getMaxTargettingRange()}（EntityWoodSpider.java:53）：
 * {@code getBrightness(1.0f) < 0.65f ? super : super * 0.5f}，黑寡妇继承木蛛同样生效。
 *
 * <p>1.21.11 目标索敌半径由 {@code TargetGoal.getFollowDistance()}（读 FOLLOW_RANGE）决定。
 * R196 亮度表：光照 13 → 0.617 &lt; 0.65，光照 14 → 0.777 ≥ 0.65，故阈值取 14。
 */
@Mixin(TargetGoal.class)
public abstract class WoodSpiderTargetRangeMixin {

    @Shadow
    protected Mob mob;

    @Inject(method = "getFollowDistance", at = @At("RETURN"), cancellable = true)
    private void icpm$woodSpiderBrightRange(CallbackInfoReturnable<Double> cir) {
        Mob self = this.mob;
        if (!(self instanceof WoodSpiderEntity) && !(self instanceof BlackWidowEntity)) {
            return;
        }
        if (self.level().getMaxLocalRawBrightness(self.blockPosition()) >= 14) {
            cir.setReturnValue(cir.getReturnValue() * 0.5);
        }
    }
}
