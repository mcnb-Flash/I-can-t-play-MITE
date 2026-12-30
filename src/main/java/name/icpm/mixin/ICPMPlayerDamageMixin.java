package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * ICPM 玩家受伤接管（R196 护甲 + 抗性 + 装盾格挡减半）。
 *
 * <p><b>根因</b>：1.12.2 的 {@code EntityPlayer.damageEntity} 是整体覆写，护甲走
 * {@code net.minecraftforge.common.ISpecialArmor.ArmorProperties.applyArmor}
 * （vanilla 百分比曲线），<b>不调用</b> {@code applyArmorCalculations}。因此挂在
 * {@code applyArmorCalculations} 上的 {@link ICPMArmorValueMixin} 对玩家从不触发
 * （护甲、抗性、格挡全失效）。本类在玩家专属路径上整体接管。
 *
 * <p><b>做法</b>：{@code @Redirect} 把 {@code ISpecialArmor.applyArmor} 的调用结果替换为
 * {@link name.icpm.feature.shield.ICPMShieldBlockHooks#computeR196DamageWithShield}，
 * 一次性完成 R196 线性减伤（护甲 + 抗性平面防护）与装盾工具格挡减半。
 * 其后的 {@code applyPotionDamageCalculations} 由 {@link ICPMPotionDefenseMixin} 中和
 * （R196 抗性已并入总防护，避免原版百分比重复减免）。
 *
 * <p>此 mixin 落在 {@code EntityPlayer} 上，{@code EntityPlayerMP} 继承同一方法，一并覆盖。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMPlayerDamageMixin {

    @Redirect(method = "damageEntity",
            at = @At(value = "INVOKE", target = "Lnet/minecraftforge/common/ISpecialArmor$ArmorProperties;applyArmor(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/util/NonNullList;Lnet/minecraft/util/DamageSource;D)F"))
    private float icpm$r196PlayerDefense(EntityLivingBase entity, NonNullList<ItemStack> armorInventory,
                                        DamageSource source, double damage) {
        return name.icpm.feature.shield.ICPMShieldBlockHooks.computeR196DamageWithShield(
                entity, source, (float) damage);
    }
}
