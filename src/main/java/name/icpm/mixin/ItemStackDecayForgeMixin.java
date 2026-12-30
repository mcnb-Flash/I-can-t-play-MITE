package name.icpm.mixin;

import name.icpm.common.ICPMWorldEvil;
import name.icpm.curse.ICPMCurse;
import name.icpm.curse.ICPMCurseManager;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Consumer;

/**
 * 诅咒：装备加速腐坏（R196 ItemStack.damageItem，玩家持有诅咒时耐久损耗 ×2），
 * 叠加世界恶意「技术不佳」×(1+0.25·level)。本 4-arg 重载是 1.20.1 所有原版耐久扣损的最终汇点。
 */
@Mixin(ItemStack.class)
public abstract class ItemStackDecayForgeMixin {

    @ModifyVariable(
            method = "hurtAndBreak",
            at = @At("HEAD"),
            ordinal = 0,
            argsOnly = true)
    private int icpm$decay(int amount, LivingEntity entity, Consumer<ItemStack> onBroken) {
        if (amount <= 0) {
            return amount;
        }
        float mult = 1.0F;
        if (entity instanceof ServerPlayer sp
                && ICPMCurseManager.INSTANCE.isCursed(sp, ICPMCurse.EQUIPMENT_DECAYS_FASTER, true)) {
            mult *= 2.0F;
        }
        mult *= ICPMWorldEvil.INSTANCE.durabilityMult();
        int r = (int) (amount * mult);
        return r < 1 ? 1 : r;
    }
}
