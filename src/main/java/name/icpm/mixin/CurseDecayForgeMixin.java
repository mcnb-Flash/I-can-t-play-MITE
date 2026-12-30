package name.icpm.mixin;

import name.icpm.common.ICPMWorldEvil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

/**
 * 诅咒：装备加速腐坏 —— R196 ItemStack.damageItem（玩家持有诅咒时 damage ×2）。
 *
 * <p>Forge 1.20.1 的 {@code ItemStack.hurtAndBreak(int, LivingEntity, Consumer)} 是所有原版耐久扣损路径的
 * 最终汇点（3 参重载，无 1.21.x 的 ServerLevel/ServerPlayer 4 参变体）。于 HEAD 直接把扣损量交给
 * {@code ICPMWorldEvil.layerDurability(player, stack, amount)} 统一层叠：
 * 腐蚀性皮肤诅咒(EQUIPMENT_DECAYS_FASTER) ×2 + 世界恶意「技术不佳」×(1+0.25×档)。
 * 仅当使用者为 ServerPlayer 时介入（诅咒挂在玩家身上）；其余调用原样返回。
 */
@Mixin(ItemStack.class)
public abstract class CurseDecayForgeMixin {

    @ModifyVariable(
            method = "hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private int icpm$curseDecay(int amount, int amountAgain, LivingEntity user, Consumer<LivingEntity> onBroken) {
        // @ModifyVariable 处理器签名 = 被改变量值 + 原方法全部参数（含被改参数本身），故 amount 重复出现
        if (amount <= 0) {
            return amount;
        }
        ItemStack self = (ItemStack) (Object) this;
        if (user instanceof net.minecraft.server.level.ServerPlayer player) {
            return ICPMWorldEvil.INSTANCE.layerDurability(player, self, amount);
        }
        return amount;
    }
}
