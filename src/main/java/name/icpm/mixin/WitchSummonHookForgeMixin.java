package name.icpm.mixin;

import name.icpm.curse.WitchSummonManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Witch;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 女巫召狼触发钩子：1.20.1 无 hurtServer（1.21 才加），改在 LivingEntity.hurt HEAD 守卫。
 * 被玩家打伤时登记一次召唤（一生一次语义在 WitchSummonManager 内）。
 */
@Mixin(LivingEntity.class)
public abstract class WitchSummonHookForgeMixin {

    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"))
    private void icpm$witchSummonOnHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof Witch witch)) {
            return;
        }
        if (witch.level().isClientSide()) {
            return;
        }
        if (source.getEntity() instanceof ServerPlayer player) {
            WitchSummonManager.INSTANCE.onWitchHurtByPlayer(witch, player);
        }
    }
}
