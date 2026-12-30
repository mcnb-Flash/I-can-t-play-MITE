package name.icpm.mixin;

import net.minecraft.item.ItemStack;
import name.icpm.feature.flint.ICPMFlintHooks;
import name.icpm.feature.quality.ICPMQualityHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 品质系统 + 打火石耐久（原 ASM retModify 双钩，改为 mixin）。
 *
 * <p>原 ASM 登记顺序：quality 先注册（内层），flint 后注册（外层，先执行）。外层 flint 接收
 * quality 的结果透传，故最终 = flint(quality(orig))。本 mixin 单点按此顺序调用，确定性一致。
 */
@Mixin(ItemStack.class)
public abstract class ICPMItemMaxDamageMixin {

    @Inject(method = "getMaxDamage", at = @At("RETURN"), cancellable = true)
    private void icpm$maxDamage(CallbackInfoReturnable<Integer> cir) {
        int original = cir.getReturnValueI();
        int quality = ICPMQualityHooks.onGetMaxDamage((ItemStack) (Object) this, original);
        int result = ICPMFlintHooks.onGetMaxDamage((ItemStack) (Object) this, quality);
        cir.setReturnValue(result);
    }
}
