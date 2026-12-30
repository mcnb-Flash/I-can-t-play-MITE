package name.icpm.mixin;

import name.icpm.common.ICPMMoonPhase;
import name.icpm.common.MobGoalSelectorAccess;
import name.icpm.common.SkeletonFrenzyState;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 骷髅系 frenzy（MITE 骨王灵感 + 血月叠加 忠实移植，infx 开发计划参考）。
 *
 * <p>触发与效果：
 * <ul>
 *   <li>骨王灵感：附近（16 格内）存在 {@code BoneLordEntity} → 移速 ×1.2 + 100% 近战 + 破门 ×2；</li>
 *   <li>血月叠加：当夜 → 100% 近战 + 破门 ×2（速度由全局 Speed I 提供，不重复叠加）；</li>
 *   <li>远程 CD ×0.67：所有骷髅族弓击间隔整体下调（基线 buff）。</li>
 * </ul>
 *
 * <p>注：1.20.1 的 AbstractSkeleton 没有 {@code getAttackInterval()}（javap 实锤），弓击间隔由
 * {@code reassessWeaponGoal()} 内的 {@code bowGoal.setMinAttackInterval(20 或 40)} 决定，
 * 故本类改为重定向该调用来实现「间隔 ×0.67」；近战强制 / 破门由 SkeletonFrenzyState 每 tick 驱动。
 */
@Mixin(AbstractSkeleton.class)
public abstract class SkeletonFrenzyForgeMixin {

    @Shadow
    protected RangedBowAttackGoal bowGoal;
    @Shadow
    protected MeleeAttackGoal meleeGoal;

    // 远程 CD ×0.67（R196 60→40）：1.20.1 的等价点是 reassessWeaponGoal 内的
    // bowGoal.setMinAttackInterval(HARD=20 / 其它=40)，重定向该调用按比例缩短。
    @Redirect(method = "reassessWeaponGoal",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/ai/goal/RangedBowAttackGoal;setMinAttackInterval(I)V"))
    private void icpm$fasterBow(RangedBowAttackGoal bowGoal, int interval) {
        bowGoal.setMinAttackInterval(Math.max(1, Math.round(interval * 0.67f)));
    }

    // 100% 近战：狂暴时强制使用近战目标，移除弓目标。
    @Inject(method = "reassessWeaponGoal", at = @At("RETURN"))
    private void icpm$forceMeleeWhenFrenzied(CallbackInfo ci) {
        AbstractSkeleton self = (AbstractSkeleton) (Object) this;
        if (self.level().isClientSide()) {
            return;
        }
        boolean frenzied = ICPMMoonPhase.INSTANCE.isBloodMoonNight(self.level())
                || SkeletonFrenzyState.INSTANCE.get(self).boneLordNear;
        if (!frenzied) {
            return;
        }
        var gs = MobGoalSelectorAccess.INSTANCE.get(self);
        if (gs == null) {
            return;
        }
        gs.removeGoal(bowGoal);
        gs.removeGoal(meleeGoal);
        gs.addGoal(4, meleeGoal);
    }
}
