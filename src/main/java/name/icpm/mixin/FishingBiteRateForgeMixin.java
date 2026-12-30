package name.icpm.mixin;

import name.icpm.ICPMItems;
import name.icpm.common.ICPMMoonPhase;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 钓鱼限制 · 咬钩速率（判决源 EntityFishHook.checkForBite）。
 *
 * <p>1.20.1 的 {@code catchingFish} 内共 3 次 {@code Mth.nextInt(RandomSource,int,int)}：
 * ordinal 0 → nibble(20,40)，ordinal 1 → timeUntilHooked(20,80)，
 * <b>ordinal 2 → timeUntilLured(100,600)</b>（即等待时长，javap 已核对：offset 876 处
 * {@code Mth.nextInt(random,100,600)} 写入字段 {@code timeUntilLured}）。
 * 故此处 @Redirect 仅占该方法的 ordinal=2 调用点，将原版等待时长按 R196 相对倍率缩放：
 * 正午最快、午夜放慢到 4 倍、雷暴与活虫各减半；蓝月恒取最快档。
 *
 * <p>注：原版在调用点之后仍会执行 {@code timeUntilLured -= lureSpeed*100}，倍率缩放作用于
 * 原版基准时长上，与 Fabric/1.21 端行为一致。此处用核心 Mixin 的 @Redirect（非 MixinExtras
 * 的 @WrapOperation），Forge 1.20.1 构建未引入 MixinExtras，且 standalone 移植无 Carpet 冲突顾虑。
 */
@Mixin(FishingHook.class)
public abstract class FishingBiteRateForgeMixin {

    /** ordinal=2 = catchingFish 内第 3 处 Mth.nextInt(RandomSource,II)：等待时长 random(100,600)。 */
    @Redirect(
            method = "catchingFish(Lnet/minecraft/core/BlockPos;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/util/Mth;nextInt(Lnet/minecraft/util/RandomSource;II)I",
                    ordinal = 2),
            require = 1
    )
    private int icpm$scaleWaitTime(RandomSource random, int min, int max) {
        int base = Mth.nextInt(random, min, max);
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
        if (ICPMMoonPhase.INSTANCE.isBlueMoonNight(serverLevel)) {
            factor = 1.0f;                       // R196：蓝月恒取最快档 chance_in = 600
        } else {
            int timeOfDay = (int) (serverLevel.getDayTime() % 24000L);
            float timeFactor = Math.min(Math.abs(timeOfDay - 5500), Math.abs(timeOfDay - 17500)) / 600.0f;
            factor = Mth.clamp(timeFactor, 1.0f, 4.0f);
        }
        // R196 canLightningStrikeAt → chance_in /= 2（雷雨天咬钩更快）
        if (serverLevel.isThundering()) {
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
            if (stack.getItem() == ICPMItems.INSTANCE.getWORM().get()) {
                return true;
            }
        }
        return false;
    }
}
