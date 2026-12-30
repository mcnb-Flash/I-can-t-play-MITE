package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.potion.Potion;
import name.icpm.feature.armor.ICPMFreeActionHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 自由行动附魔 · 减速药水减免（R196 类型化减伤 · 麻痹部分）—— 1.12.2 注入点。
 *
 * <p><b>R196 判决源</b>（{@code Potion.java:233-247}）：
 * <pre>
 * if (this.getName().equals("potion.moveSlowdown")
 *     &amp;&amp; (free_action = getFreeActionModifier(entity)) &gt; 0) {
 *     modifier.setAmount(modifier.getAmount()
 *         * (1.0f - (float)free_action * 0.8f / (float)Enchantment.free_action.getNumLevels()));
 * }
 * </pre>
 * —— 即：<b>减速药水</b>的属性修饰量，按自由行动等级乘以 {@code (1 − 等级×0.8/4)}。
 *
 * <p><b>1.12.2 落点</b>：{@code Potion.applyAttributesModifiersToEntity(EntityLivingBase, AbstractAttributeMap, int)}
 * 与 R196 <b>逐字同构</b>（javap 实证）：遍历 {@code attributeModifierMap} → 取实例 →
 * {@code removeModifier} → 用 {@code getAttributeModifierAmount(level, mod)} 新建
 * {@code AttributeModifier} → {@code applyModifier}。
 * R196 多出的正是上面那段「乘系数」，本移植在同一位置等价实现。
 *
 * <p><b>实现方式：@Redirect 拦截 {@code Potion.getAttributeModifierAmount(int, AttributeModifier)}</b>。
 * 该方法的返回值就是原版准备施加的<b>最终修饰量</b>（含 amplifier 倍率，
 * 字节码实证：{@code return mod.getAmount() * (amplifier + 1);}），
 * 正是 R196 要乘系数的那一个量 → 在返回值上乘 {@code (1 − 系数)} 与 R196 <b>逐字等价</b>。
 *
 * <p><b>为什么不能读药水的属性修饰表</b>（本批实测坑，勿改回）：
 * <ul>
 *   <li>1.12.2 <b>编译期</b>（{@code forgeBin}）的 {@code Potion} 有
 *       {@code getAttributeModifierMap()}，但<b>运行期实际加载的 {@code Potion} 类没有这个方法</b>
 *       —— 运行期是 FG2 dev 的 deobf 环境（{@code [FML] Managed to load a deobfuscated
 *       Minecraft name ... Skipping runtime deobfuscation}），
 *       实测运行期 {@code Potion} 的 25 个声明方法中<b>不含</b> {@code getAttributeModifierMap}
 *       （诊断输出 {@code [ICPM-DIAG]}）→ 调用它必得
 *       {@code NoSuchMethodError: Potion.getAttributeModifierMap()} 崩服；</li>
 *   <li>而 {@code getAttributeModifierAmount} / {@code getName()} /
 *       {@code applyModifier()} / {@code removeModifier()} / {@code getID()} 等
 *       <b>全部在运行期存在</b>（同批诊断实测）→ 本 mixin 只依赖这批已验证方法。</li>
 * </ul>
 *
 * <p><b>实体传递</b>：{@code @Redirect} 拿不到外层方法的 {@code entity} 参数，
 * 故用 {@code @Inject(HEAD)} 把它暂存到自有类的 {@link ThreadLocal}
 * （{@code Potion} 是全局共享单例，用实例字段会串味），Redirect 处读取后即用。
 *
 * <p><b>1.12.2 差异</b>：R196 用 {@code this.getName().equals("potion.moveSlowdown")}
 * 字符串比较，1.12.2 用引用比较 {@code MobEffects.SLOWNESS}（1.12.2 的减速药水名为
 * {@code effect.moveSlowdown}，字符串已被 1.9+ 改名体系取代，引用比较更精确）。
 *
 * <p><b>关于 R196 那行 {@code instanceof EntityPlayer} 提前 continue</b>：
 * R196 原文在循环内有
 * {@code if (entity instanceof EntityPlayer && (this == moveSlowdown || this == moveSpeed)) continue;}
 * —— 因为 R196 <b>玩家</b>的移动速度走它<b>自有</b>的速度系统
 * （{@code getSpeedBoostOrSlowDownFactor()}，减速幅度 −0.2/级），
 * <b>不</b>靠 {@code MOVEMENT_SPEED} 属性修饰；只有<b>生物</b>才走属性修饰。
 * 1.12.2 <b>没有</b> R196 那套速度系统（玩家与生物都靠属性修饰），
 * 若照搬这行 continue，玩家的减速将<b>完全失效</b> → 本移植<b>不</b>照搬，
 * 改为在属性修饰层直接施加 R196 的减免公式。
 * 效果等价性：R196 玩家路径是「减速量 = −0.2×(amp+1)，再 ×(1−抗性)」，
 * 本移植是「属性修饰量 = −0.15×(amp+1)，再 ×(1−抗性)」——
 * <b>减免比例一致</b>，仅基础幅度随 1.12.2 原版数值不同（平台差异，非移植缺口）。
 * 至于 R196 那条「玩家走自有速度系统」的路径，其减免点
 * （{@code getResistanceToParalysis()} 作用于 {@code getSpeedBoostVsSlowDown()}）
 * 在 1.12.2 <b>平台受限</b>，详见
 * {@link name.icpm.feature.armor.ICPMFreeActionHooks} 的「平台受限口径」说明。
 *
 * @author ICPM
 */
@Mixin(Potion.class)
public abstract class ICPMFreeActionPotionMixin {

    /**
     * 暂存本次 {@code applyAttributesModifiersToEntity} 的目标实体，
     * 供 {@code @Redirect} 处计算自由行动抗性。
     */
    @Inject(method = "applyAttributesModifiersToEntity", at = @At("HEAD"))
    private void icpm$faCaptureEntity(EntityLivingBase entity,
                                       net.minecraft.entity.ai.attributes.AbstractAttributeMap attributes,
                                       int amplifier, CallbackInfo ci) {
        ICPMFreeActionHooks.setCurrentEntity(entity);
    }

    /**
     * 方法结束时清空暂存的实体，避免跨次调用残留。
     */
    @Inject(method = "applyAttributesModifiersToEntity", at = @At("RETURN"))
    private void icpm$faReleaseEntity(EntityLivingBase entity,
                                       net.minecraft.entity.ai.attributes.AbstractAttributeMap attributes,
                                       int amplifier, CallbackInfo ci) {
        ICPMFreeActionHooks.clearCurrentEntity();
    }

    /**
     * R196 减速药水减免：把原版算出的属性修饰量按自由行动等级缩放。
     *
     * <p>R196：{@code modifier.setAmount(modifier.getAmount() * (1 − 等级×0.8/4))}。
     * 这里的 {@code amount} 已被原版换算为 {@code mod.getAmount() × (amplifier+1)}，
     * 与 R196 取同一个量，缩放等价。
     */
    @Redirect(method = "applyAttributesModifiersToEntity",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/potion/Potion;"
                            + "getAttributeModifierAmount(ILnet/minecraft/entity/ai/attributes/AttributeModifier;)D"))
    private double icpm$faScaleSlowdown(Potion instance, int amplifier, AttributeModifier modifier) {
        Potion self = (Potion) (Object) this;
        // 减免计算在自有类内完成（自有类不依赖任何运行期缺失方法）
        return ICPMFreeActionHooks.scaleR196SlowdownAmount(self, modifier.getAmount()
                * (amplifier + 1));
    }
}
