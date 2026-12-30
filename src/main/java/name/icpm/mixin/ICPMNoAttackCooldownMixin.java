package name.icpm.mixin;

import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196「无攻击冷却」——1.6.4 完全没有攻击充能机制，每一次点击都按满伤害结算。
 *
 * <p><b>判定源（R196）</b>：对判决源 {@code EntityPlayer.java} / {@code EntityLivingBase.java}
 * 整文件检索 {@code attackStrength} / {@code attackCooldown} / {@code ticksSinceLastSwing} /
 * {@code getCooledAttackStrength} 全部 0 匹配（仅存手臂挥动动画 {@code swingProgress}）。
 * 玩家挥击只受「挥臂动画 + 目标受击无敌帧」限制。攻击冷却与充能伤害缩放是 <b>1.9 才引入</b>的机制。
 *
 * <p><b>1.12.2 真实链路（javap -c 实证，非猜测）</b>：
 * <pre>
 *   EntityPlayer.attackTargetEntityWithCurrentItem(Entity):
 *     getEntityAttribute(ATTACK_DAMAGE).getAttributeValue()   -> f2   // 含手持剑的属性修饰
 *     EnchantmentHelper.getModifierForCreature(mainhand, attr) -> f3
 *     getCooledAttackStrength(0.5F)                           -> f    // ← 本 mixin 拦截点（充能 0~1）
 *     f2 = f2 * (0.2F + f * f * 0.8F)                         // 原版缩放（平方曲线）
 *     f3 = f3 * f                                             // 克制附魔也乘充能
 *     resetCooldown()
 *     if (f2 > 0 || f3 > 0):
 *       flag5 = f > 0.9F                                      // "充能满" 门控
 *       if (isSprinting && flag5) { 击退音效; ++knockback }   // sprint 击退加成
 *       if (flag5) { crit 判定（fallDistance>0 && !onGround ...）}  // 暴击资格
 *       ...
 *       flag10 = flag5 && !riding && !sprint击退 && onGround
 *                && (distanceWalked差 < moveSpeed) && 主手是 ItemSword   // 横扫资格
 *     target.attackEntityFrom(causePlayerDamage(this), f2)
 * </pre>
 *
 * <p><b>实现取舍（与 1.21.11 树同口径）</b>：直接让 {@code getCooledAttackStrength} 恒返回
 * {@code 1.0F}（满充能），而不是去调大 {@code ATTACK_SPEED} 属性——把攻速调到极大并不能得到 1.0
 * （ticker 刚被重置时 {@code (0 + 0.5) / delay} 仍 &lt; 1，且 delay→0 会除零/得 NaN）。
 * 返回 1.0 时 {@code 0.2 + f²·0.8 = 1.0}，对任何形式的缩放公式都恰好等于「满充能伤害」。
 *
 * <p><b>已记录的取舍</b>：R196 无「横扫攻击」（1.9+ 机制），1.12.2 的横扫资格由同一个
 * {@code f > 0.9} 门控 → 恒满充能后横扫在地面持剑静止移动时变为可用。
 * 这与 1.21.11 树的口径一致（该树同样只中和充能缩放、保留平台原生横扫），
 * 两端口行为保持一致；若要彻底禁横扫需另注入 {@code attackTargetEntityWithCurrentItem}
 * 改写 flag10，代价是该方法字节码复杂、注入易崩，收益仅一个平台原生特效，故不做。
 *
 * <p>附带效果（与 1.6.4 一致，非取舍）：客户端准星攻击指示器恒满格（1.6.4 准星本就没有该指示）；
 * 「按住左键」连续攻击不再被充能门控（1.6.4 同样是按住即连续挥击）。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMNoAttackCooldownMixin {

    /** 满充能：恒返回 1.0f（等价于"每次挥击都等满了再打"）。 */
    @Inject(method = "getCooledAttackStrength", at = @At("HEAD"), cancellable = true)
    private void icpm$noAttackCooldown(float adjustTicks, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(1.0F);
    }
}
