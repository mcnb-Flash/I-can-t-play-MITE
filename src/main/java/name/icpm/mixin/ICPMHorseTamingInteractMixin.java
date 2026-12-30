package name.icpm.mixin;

import name.icpm.feature.taming.ICPMHorseTamingHooks;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 逆反窗口内拒绝喂食（原 ASM HEAD_CANCEL_IF 钩，改 mixin）。
 *
 * <p><b>目标必须是 EntityHorse</b>：1.12.2 的 processInteract(EntityPlayer, EnumHand) 只声明在
 * EntityHorse 上，AbstractHorse 无此方法（精确类名索引）。钩子返回 true → 取消交互（拒食）。
 */
@Mixin(EntityHorse.class)
public abstract class ICPMHorseTamingInteractMixin {

    @Inject(method = "processInteract(Lnet/minecraft/entity/player/EntityPlayer;Lnet/minecraft/util/EnumHand;)Z",
            at = @At("HEAD"), cancellable = true)
    private void icpm$horseProcessInteract(EntityPlayer player, EnumHand hand, CallbackInfoReturnable<Boolean> cir) {
        if (ICPMHorseTamingHooks.onProcessInteract((EntityHorse) (Object) this, player, hand)) {
            cir.setReturnValue(false); // 逆反窗口内：拒绝交互
            cir.cancel();
        }
    }
}
