package name.icpm.mixin;

import name.icpm.common.ICPMMixinShared;
import name.icpm.common.ICPMShieldHelper;
import name.icpm.item.ICPMToolProperties;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Consumer;

/**
 * 装盾工具格挡减伤 + 工具扣耐久（Forge 1.20.1 适配，忠实移植 R196 Damage.applyTargetDefenseModifiers）。
 *
 * <p>R196 逻辑：若受击者是玩家、伤害不无视寻常护甲、且玩家正在格挡（isBlocking），
 * 则 amount /= 2 并 floor 到 1；同时手持工具承受 (int)(减半后伤害 × 攻击衰减率) 的耐久消耗。
 *
 * <p>在 {@code LivingEntity.getDamageAfterMagicAbsorb} 的 RETURN 将最终伤害减半（护甲/魔抗均已结算），
 * 并对装盾工具扣耐久。严格遵循"仅伤害减半(下限1) + 工具扣耐久；不挡箭、不免疫击退"：
 *  - 不挡箭：显式排除 IS_PROJECTILE 来源（双保险，装盾工具非 ShieldItem 本就不挡箭）；
 *  - 不免疫击退：不触碰击退逻辑。
 *
 * <p>扣耐久走既有层叠耐久通道（setPendingBreakCost + hurtAndBreak(1,...)），由
 * {@code ICPMToolDurabilityForgeMixin} 统一施加腐蚀性皮肤诅咒×2 + 技术不佳倍率 + 耐久三减免，
 * 与服务端攻击/挖掘耐久一致。减伤与扣耐久仅服务端执行。
 */
@Mixin(LivingEntity.class)
public class ShieldBlockHurtForgeMixin {

    @Inject(method = "getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("RETURN"), cancellable = true)
    private void icpm$blockModifyDamage(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (!(self instanceof Player player)) {
            return;
        }
        if (player.level().isClientSide()) {
            return;
        }
        if (isBlockingWithShield(player, source)) {
            float reduced = Math.max(cir.getReturnValue() / 2.0f, 1.0f);
            applyBlockDurability(player, reduced);
            cir.setReturnValue(reduced);
            cir.cancel();
        }
    }

    /**
     * 重写 isBlocking()，使"正在使用装盾工具且使用动画为 BLOCK"时返回 true，
     * 从而呈现抬手格挡姿态并与任何检查 isBlocking() 的原版逻辑保持一致（原版盾牌逻辑不受影响）。
     */
    @Inject(method = "isBlocking", at = @At("HEAD"), cancellable = true)
    private void icpm$isBlocking(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self instanceof Player player && player.isUsingItem()) {
            ItemStack useItem = player.getUseItem();
            if (ICPMShieldHelper.hasShield(useItem) && useItem.getUseAnimation() == UseAnim.BLOCK) {
                cir.setReturnValue(true);
                cir.cancel();
            }
        }
    }

    /** 玩家是否正用装盾工具格挡（且来源可被格挡）。 */
    private boolean isBlockingWithShield(Player player, DamageSource source) {
        if (!player.isUsingItem()) {
            return false;
        }
        ItemStack useItem = player.getUseItem();
        if (!ICPMShieldHelper.hasShield(useItem)) {
            return false;
        }
        if (useItem.getUseAnimation() != UseAnim.BLOCK) {
            return false;
        }
        // 无视寻常护甲的伤害（如摔落/虚空）不被格挡
        if (source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return false;
        }
        // 不挡箭（严格 R196 选择）
        return !source.is(DamageTypeTags.IS_PROJECTILE);
    }

    /** 对格挡工具扣耐久，公式 (int)(减半后伤害 × 攻击衰减率)，由层叠耐久体系处理耐久三。 */
    private void applyBlockDurability(Player player, float reduced) {
        ItemStack tool = player.getUseItem();
        if (tool.isEmpty()) {
            return;
        }
        float rate = ICPMToolProperties.INSTANCE.getAttackDecayRate(tool);
        int cost = (int) (reduced * rate);
        if (cost <= 0) {
            return;
        }
        // 走既有层叠耐久通道（腐蚀/技术不佳/耐久三），与服务端一致
        ICPMMixinShared.setPendingBreakCost(cost);
        tool.hurtAndBreak(1, player, (Consumer<LivingEntity>) (_e) -> { });
    }
}
