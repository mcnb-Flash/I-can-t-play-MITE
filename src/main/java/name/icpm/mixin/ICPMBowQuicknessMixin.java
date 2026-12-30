package name.icpm.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import name.icpm.common.ICPMEnchantEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 迅捷附魔（R196 EnchantmentQuickness / ItemBow.getTicksForMaxPull 移植）。
 *
 * <p>R196 判决源（{@code ItemBow.java:50-52}）：
 * <pre>{@code
 * getTicksForMaxPull = 20 - round(10 * lvlFraction)  // lvlFraction = lvl / numLevels
 * }</pre>
 * quickness 的 numLevels=5（{@code Enchantment.java:107-113} 默认 getNumLevels），
 * 每级 −2 tick，满级 V 为 10 tick 拉满（原版满拉 20 tick）。
 * R196 拉力曲线 {@code (f²+2f)/3}（{@code ItemBow.java:58-60}）与 1.21.11
 * {@code BowItem.getPowerForTime} 完全一致（f = ticks/20）。故把传入的按住 tick
 * 按 {@code 20/ticksForMaxPull} 放大，即可忠实复现「满级 10 tick 即满拉」。
 *
 * <p>R196 {@code EntityArrow} 全类无 quickness 箭速加成——缩短拉弓时间后同一按住时长
 * 自然蓄力更满，这才是 quickness 的全部效果；Fabric 旧版额外的 +6%/级箭速属自增，已移除
 * （见 {@link ICPMArrowEnchantMixin}）。
 *
 * <p>旧实现注入 {@code getUseDuration} 减 lvl*2 无效：1.21 {@code releaseUsing} 内
 * {@code i = getUseDuration − remainingUseTicks = 实际按住 tick}，在哨兵 72000 上减 lvl*2
 * 会从 useDuration 与 remaining 两侧同时抵消，i 恒等于按住 tick，故旧注入是死代码。
 *
 * <p>实现：{@code releaseUsing} HEAD 注入按方法参数算出 {@code ticksForMaxPull} 存字段；
 * 在 {@code getPowerForTime} 调用处用 {@code @WrapOperation} 改写传入 tick（MixinExtras 不占
 * redirect 槽位，避免与其它 mod 冲突，符合项目约定）。{@code releaseUsing} 整个方法体在服务端
 * tick 主线程内同步执行、不被其它玩家交错，字段捕获安全。
 */
@Mixin(BowItem.class)
public abstract class ICPMBowQuicknessMixin {

    @Unique
    private int icpm$ticksForMaxPull = 20;

    @Inject(method = "releaseUsing", at = @At("HEAD"))
    private void icpm$captureQuickness(ItemStack stack, Level level, LivingEntity shooter,
                                       int timeLeft, CallbackInfoReturnable<Boolean> cir) {
        int lvl = ICPMEnchantEffects.level(shooter.level(), stack, "quickness");
        // R196: ticksForMaxPull = 20 - round(10 * lvl/5) = 20 - 2*lvl（lvl 1..5 → 18..10）
        this.icpm$ticksForMaxPull = lvl <= 0 ? 20 : Math.max(1, 20 - 2 * lvl);
    }

    @WrapOperation(
            method = "releaseUsing",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/BowItem;getPowerForTime(I)F")
    )
    private float icpm$quicknessDraw(int ticks, Operation<Float> original) {
        if (this.icpm$ticksForMaxPull == 20) {
            return original.call(ticks);
        }
        // 把实际按住 tick 折算到原版 20-tick 基准，使 ticksForMaxPull tick 即达满蓄力
        return original.call((int) (ticks * 20.0f / this.icpm$ticksForMaxPull));
    }
}
