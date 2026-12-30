package name.icpm.mixin;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.MushroomCow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShearsItem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * ICPM 剪取动物交互（R196 ItemShears 剪羊毛/剪蘑菇牛 50 点耐久 + 右键去抖）。
 *
 * <p>1.20.1：剪羊毛/剪蘑菇牛走实体的 {@code mobInteract}（Sheep/MushroomCow 均覆写该方法）。
 * 本 mixin 注入两者：
 * <ul>
 *   <li>{@code @Redirect(ItemStack.is(Item))}：把 {@code stack.is(Items.SHEARS)} 放宽为「任意 ShearsItem 子类」
 *       （ICPM 自定义剪刀均为独立 ShearsItem 注册，原版判定下剪不了羊/蘑菇牛）；其余 {@code is} 比对走原逻辑。</li>
 *   <li>{@code @Inject(HEAD, cancellable)}：去抖冷却窗口内拦截再次剪取。</li>
 *   <li>{@code @Inject(RETURN)}：剪取成功后补扣耐久到合计 50 点（原版已扣 1，此处补 49），并刷新去抖时刻。</li>
 * </ul>
 *
 * <p>⚠️ 1.20.1 的 {@code ItemStack.hurtAndBreak} 第三参为 {@code Consumer<LivingEntity>}（非 1.21 的 EquipmentSlot），
 * 此处传空 Consumer。
 */
@Mixin({Sheep.class, MushroomCow.class})
public abstract class ShearsInteractForgeMixin {

    private static final Map<UUID, Long> LAST_SHEAR_USE = new ConcurrentHashMap<>();
    private static final long SHEAR_USE_DELAY_TICKS = 10L;

    private static boolean onShearCooldown(UUID id, long now) {
        Long last = LAST_SHEAR_USE.get(id);
        return last != null && (now - last) < SHEAR_USE_DELAY_TICKS;
    }

    private static void markShearUse(UUID id, long now) {
        LAST_SHEAR_USE.put(id, now);
    }

    @Redirect(method = "mobInteract",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemStack;is(Lnet/minecraft/world/item/Item;)Z"))
    private boolean icpm$acceptIcpmShears(ItemStack stack, Item item) {
        if (item == Items.SHEARS && stack.getItem() instanceof ShearsItem) {
            return true;
        }
        return stack.is(item);
    }

    @Inject(method = "mobInteract", at = @At("HEAD"), cancellable = true, require = 1)
    private void icpm$shearCooldownHead(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (player == null || player.level().isClientSide()) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !(stack.getItem() instanceof ShearsItem)) {
            return;
        }
        if (onShearCooldown(player.getUUID(), player.level().getGameTime())) {
            cir.setReturnValue(InteractionResult.PASS);
        }
    }

    @Inject(method = "mobInteract", at = @At("RETURN"), require = 1)
    private void icpm$shearEntityDurability(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> cir) {
        if (player == null || player.level().isClientSide()) {
            return;
        }
        InteractionResult result = cir.getReturnValue();
        if (result == null || !result.consumesAction()) {
            return;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty() || !(stack.getItem() instanceof ShearsItem)) {
            return;
        }
        // 1.20.1: hurtAndBreak(int, T extends LivingEntity, Consumer<T>)
        stack.hurtAndBreak(49, player, (LivingEntity p) -> {});
        markShearUse(player.getUUID(), player.level().getGameTime());
    }
}
