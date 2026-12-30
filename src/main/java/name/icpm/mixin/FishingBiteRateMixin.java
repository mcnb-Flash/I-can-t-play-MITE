package name.icpm.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import name.icpm.common.ICPMMoonPhase;
import name.icpm.item.ICPMItems;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * R196 钓鱼限制 · 咬钩速率（判决源 {@code EntityFishHook.java:180-196 checkForBite()}）：
 *
 * <pre>
 *   time_of_day = getAdjustedTimeOfDay();                                  // 0..24000
 *   time_factor = min(|tod-5500|, |tod-17500|) / 600.0f;
 *   chance_in   = isBlueMoon ? 600 : clamp(600 * time_factor, 600, 2400);
 *   if (canLightningStrikeAt(...))  chance_in /= 2;    // 雷暴 → 咬钩翻倍快
 *   if (skillsEnabled && !hasSkill(FISHING)) chance_in *= 2;   // 无技能 → 更慢（ICPM 无技能系统，跳过）
 *   for (fortune 每级) chance_in = chance_in * 9 / 10;  // 海之眷顾 → 更快（1.21 由 lure/luck 等价承担，跳过）
 *   if (快捷栏有活虫) chance_in *= 0.5;                 // 饵 → 咬钩翻倍快
 *   return rand.nextInt(chance_in) == 0;               // 每 tick 1/chance_in 概率
 * </pre>
 *
 * <b>1.21 映射方式</b>：1.21 不再「每 tick 掷骰」，而是一次性给出等待时长
 * {@code timeUntilLured = random(100,600) - lureReduction}（见 {@code FishingHook.tickFishingLogic}
 * 字节码 offset 870-896）。R196 的 {@code chance_in} 即「期望等待 tick 数」，二者同量纲，
 * 故这里把 R196 的 <i>相对倍率</i>（{@code chance_in / 600}，取值 1.0~4.0）乘到等待时长上：
 * 正午最快、午夜放慢到 4 倍、雷暴与活虫各减半。基线量级仍沿用 1.21 原版（不整体放慢约 6 倍）。
 *
 * <p><b>为何用 @WrapOperation 而非 @Redirect</b>：{@code @Redirect} 对同一调用点是独占的，
 * 与其它 mod（如 Carpet）的 redirect 冲突会直接 InjectionError 崩世界；MixinExtras 的
 * {@code @WrapOperation} 不占槽位，可链式共存（项目既定约定）。
 */
@Mixin(FishingHook.class)
public abstract class FishingBiteRateMixin {

    /** ordinal=2 = tickFishingLogic 内第 3 处 Mth.nextInt(RandomSource,II)：等待时长 random(100,600)。 */
    @WrapOperation(
            method = "catchingFish(Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/util/Mth;nextInt(Lnet/minecraft/util/RandomSource;II)I",
                    ordinal = 2)
    )
    private int icpm$scaleWaitTime(RandomSource random, int min, int max, Operation<Integer> original) {
        int base = original.call(random, min, max);
        float factor = icpm$r196BiteFactor();
        if (factor == 1.0f) {
            return base;
        }
        return Math.max(1, (int) (base * factor));
    }

    /** R196 chance_in / 600 的相对倍率。 */
    private float icpm$r196BiteFactor() {
        FishingHook hook = (FishingHook) (Object) this;
        if (!(hook.level() instanceof ServerLevel serverLevel)) {
            return 1.0f;
        }
        float factor;
        if (ICPMMoonPhase.isBlueMoonNight(serverLevel)) {
            factor = 1.0f;                       // R196：蓝月恒取最快档 chance_in = 600
        } else {
            int timeOfDay = (int) (serverLevel.getDayTime() % 24000L);
            float timeFactor = Math.min(Math.abs(timeOfDay - 5500), Math.abs(timeOfDay - 17500)) / 600.0f;
            factor = Mth.clamp(timeFactor, 1.0f, 4.0f);
        }
        // R196 EntityFishHook.java:183-185 `canLightningStrikeAt(x, y+1, z)` → chance_in /= 2。
        // 该方法要求"当前位置可见天空的降水"（World.java:4468-4480），非全局雷暴标志。
        // 1.21.11 `isRainingAt(pos)` = isRaining + canSeeSky + 降水高度 + 群系降水类型，
        // 是该局部判定的平台等价；用浮标上方一格复刻 R196 的 y+1。
        if (serverLevel.isRainingAt(hook.blockPosition().above())) {
            factor *= 0.5f;
        }
        // R196：快捷栏持有活虫 → chance_in *= 0.5（上饵后咬钩更快）
        Entity owner = hook.getOwner();
        if (owner instanceof Player player && icpm$hasWorm(player)) {
            factor *= 0.5f;
        }
        return factor;
    }

    /** R196 inventory.getHotbarSlotContainItem(Item.wormRaw)：仅查快捷栏 9 格。 */
    private static boolean icpm$hasWorm(Player player) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ICPMItems.WORM)) {
                return true;
            }
        }
        return false;
    }
}
