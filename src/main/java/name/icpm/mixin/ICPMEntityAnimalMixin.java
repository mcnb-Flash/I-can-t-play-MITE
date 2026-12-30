package name.icpm.mixin;

import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMSpook;

/**
 * 牧场系统挂在 {@code EntityAnimal} 上的两处。
 *
 * <ul>
 *   <li>{@code getBlockPathWeight}：R196 让动物在寻路时对"有草、有水"的格子额外给 20 分
 *       （{@code EntityLivestock.java:335-346}），这是它们会主动往食物和水边挪的原因；</li>
 *   <li>{@code consumeItemFromStack}：被喂食时 +0.5 饱食（{@code :348-354 onFoodEaten}）。</li>
 * </ul>
 *
 * <p>繁殖继承不在这里 —— 1.12.2 的幼崽是在 {@code EntityAIMate.spawnBaby} 里造出来的，
 * 见 {@link ICPMEntityAIMateMixin}。
 */
@Mixin(EntityAnimal.class)
public abstract class ICPMEntityAnimalMixin {

    @Inject(method = "getBlockPathWeight", at = @At("RETURN"), cancellable = true)
    private void icpm$livestockPathWeight(BlockPos pos, CallbackInfoReturnable<Float> cir) {
        EntityAnimal self = (EntityAnimal) (Object) this;
        if (!ICPMLivestock.isLivestock(self)) {
            return;
        }
        float weight = ICPMLivestock.pathWeight(self, pos);
        if (!Float.isNaN(weight)) {
            cir.setReturnValue(weight);
        }
    }

    @Inject(method = "consumeItemFromStack", at = @At("HEAD"))
    private void icpm$onFed(EntityPlayer player, ItemStack stack, CallbackInfo ci) {
        EntityAnimal self = (EntityAnimal) (Object) this;
        if (ICPMLivestock.isLivestock(self)) {
            ICPMLivestock.onFed(self);
        }
    }

    /**
     * R196 {@code EntityAnimal.attackEntityFrom}（{@code :151-172}）的负效果分支：
     * 记仇 / 通知同类 / {@code fleeingTick=60} / AI 关闭时移速 ×2 修正 / 清目标 / 清发情。
     *
     * <p>1.12.2 {@code attackEntityFrom} 返回 true 即"伤害成立"（未无敌、未被取消），
     * 对应 R196 {@code result.entityWasNegativelyAffected()}。狼等覆写者最终仍会回到
     * {@code EntityAnimal.attackEntityFrom}（{@code super} 链），所以这里一处即可。
     */
    @Inject(method = "attackEntityFrom", at = @At("RETURN"))
    private void icpm$onHarmed(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        EntityAnimal self = (EntityAnimal) (Object) this;
        if (!cir.getReturnValue() || self.world.isRemote) {
            return;
        }
        ICPMSpook.afterAnimalDamaged(self, source);
    }
}
