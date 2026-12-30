package name.icpm.mixin;

import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 护甲耐久随机分摊（R196 {@code InventoryPlayer.tryDamageArmor} 忠实移植）—— 1.12.2 mixin 注入点。
 *
 * <p><b>注入点</b>：{@code InventoryPlayer.damageArmor(float)}
 * （1.12.2 里 {@code EntityPlayer.damageArmor} 不调 super，而是委托给
 * {@code InventoryPlayer.damageArmor(F)V} —— 后者正是「玩家护甲栏」的原版分摊入口，
 * 与 R196 的 {@code InventoryPlayer.tryDamageArmor} 语义一一对应；
 * SRG 名 = {@code func_70449_g}，MCP→SRG 映射见 {@code mixins.icpm.refmap.json}）。
 *
 * <p>原版按「各件最大耐久占比」把伤害<b>按比例</b>摊到每件护甲；R196 则是把「护甲吸收的伤害」
 * 当耐久池<b>随机</b>分摊（见 {@link name.icpm.feature.armor.ICPMArmorDurabilityHooks}）。
 * 本 mixin 在原版分摊<b>之前</b>接管，玩家走 R196 规则。
 *
 * @author ICPM
 */
@Mixin(InventoryPlayer.class)
public abstract class ICPMArmorDurabilityMixin {

    @Inject(method = "damageArmor", at = @At("HEAD"), cancellable = true)
    private void icpm$r196ArmorDurability(float amount, CallbackInfo ci) {
        InventoryPlayer self = (InventoryPlayer) (Object) this;
        // damageArmor(float) 不带伤害源 → 取玩家最近一次伤害源（R196 用的是本次伤害源）
        DamageSource source = self.player != null ? self.player.getLastDamageSource() : null;
        if (name.icpm.feature.armor.ICPMArmorDurabilityHooks.applyR196Durability(self.player, amount, source)) {
            ci.cancel();
        }
    }
}
