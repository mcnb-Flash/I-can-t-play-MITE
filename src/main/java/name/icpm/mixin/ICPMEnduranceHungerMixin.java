package name.icpm.mixin;

import name.icpm.common.ICPMFoodStats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 耐力附魔（R196 endurance）正确作用点：活动饥饿消耗减免。
 *
 * <p>R196 EntityPlayer.java:1273：近战攻击命中后
 * {@code addHungerServerSide(0.3f * getEnduranceModifier(this))}。
 * 1.21.11 无 addHungerServerSide，改由 {@link ICPMFoodStats#addActivityHunger} 承接；
 * 附魔等级取全身装备最大等级，公式 1-0.2×lvl 均在该方法内实现。
 *
 * <p>仅服务端（ServerPlayer）；创造模式由 addActivityHunger 内部守卫排除。
 */
@Mixin(ServerPlayer.class)
public abstract class ICPMEnduranceHungerMixin {

    @Inject(method = "attack", at = @At("TAIL"))
    private void icpm$enduranceAttackHunger(Entity target, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        // R196: 0.3f * enduranceModifier；仅命中生物才计（attack TAIL 已含命中判定后的路径）
        ICPMFoodStats.addActivityHunger(player, 0.3f);
    }
}
