package name.icpm.mixin;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * ICPM 盔甲值替换（R196 ItemArmor / Damage.applyTargetDefenseModifiers 忠实移植）。
 *
 * <p>MITE 护甲体系（线性减法，非原版百分比曲线）：
 * <pre>
 *   totalProtection = Σ(部件数 × 材质保护 ÷ 24 × 耐久损伤因子) + 附魔保护
 *   reduced = max(amount - totalProtection, 1)
 * </pre>
 * <ul>
 *   <li>材质保护（R196 ItemArmor.getMaterialProtection）：leather=2、铜/银=7、金=6、
 *       铁/远古金属=8、秘银=9、精金=10；锁甲 −2（铁锁甲=6、铜锁甲=5、金锁甲=4）；
 *       钻石（MITE 无此材质）视作铁=8、下界合金视作 10。</li>
 *   <li>部件数（R196 ItemHelmet/Cuirass/Leggings/Boots）：头盔=5、胸甲=8、护腿=7、靴子=4
 *       （与 ICPMItems 的 *_COMPONENTS 常量一致）。</li>
 *   <li>耐久损伤因子（R196 getDamageFactor）：非玩家=0.5；最后 1 点耐久=0；
 *       否则 clamp(2 − 损伤/最大×2, 0, 1)。</li>
 *   <li>附魔保护：1.21.11 的 {@code EnchantmentHelper.getDamageProtection(ServerLevel, LivingEntity, DamageSource)}。</li>
 *   <li>绕过护甲（R196 bypassesMundaneArmor）：DamageTypeTags.BYPASSES_ARMOR 不削减。</li>
 * </ul>
 *
 * <p>注入点 {@code LivingEntity.getDamageAfterArmorAbsorb(DamageSource, float)}（1.21.11 伤害链
 * 护甲减伤入口，refmap 实证 method_6132）。HEAD cancel 完全接管；R196 的药水保护
 * （抗性提升→平板甲 +5×(amp+1)，火烧抗性→火伤平板甲）在此与护甲/附魔一并折算
 * （忠实 R196 getTotalProtectionOfPotionEffects，2026-09-26 用户+Infx 双核实）。原版
 * getDamageAfterMagicAbsorb 的百分比抗性经本类 icpm$undoVanillaResistance（RETURN 注入）中性化，
 * 避免重复减免；ShieldBlockHurtMixin 在该方法 RETURN 的格挡减半不受影响（与还原除算可交换，顺序无关）。
 * ICPMCombatEnchantMixin 的穿刺注入在 RETURN（其后执行），无冲突。
 */
@Mixin(LivingEntity.class)
public abstract class ICPMArmorValueMixin {

    private static final EquipmentSlot[] ARMOR_SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    @Inject(method = "getDamageAfterArmorAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("HEAD"), cancellable = true)
    private void icpm$miteArmorAbsorb(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide()) {
            return;
        }
        // R196 applyTargetDefenseModifiers：bypassesMundaneArmor 的伤害无视护甲
        if (source.is(DamageTypeTags.BYPASSES_ARMOR)) {
            return;
        }
        float armorProt = icpm$armorProtection(self);
        // 穿刺附魔（R196 Damage.java:223-224）：piercing = levelFraction × 5.0f 为【定点护甲点扣减】，
        // effective_protection = max(total_protection − piercing, 0)；只削护甲部分，不动附魔保护。
        // 忠实修复：由旧版"每级砍 20% 护甲比例"改为"按分数减最多 5 点护甲"。
        // 抗性提升（R196 忠实特性，2026-09-26 用户+Infx 双核实）：原版百分比改为平板甲 +5×(amp+1)，
        // 在此与护甲/附魔一并折算；原版 getDamageAfterMagicAbsorb 的百分比抗性经 icpm$undoVanillaResistance 中性化，避免重复减免。
        float piercedArmor = Math.max(0.0f, armorProt - icpm$piercePoints(source));
        float protection = piercedArmor + icpm$enchantProtection(self, source) + icpm$potionProtection(self, source);
        float reduced = Math.max(amount - protection, 1.0f);
        cir.setReturnValue(reduced);
        cir.cancel();
    }

    /**
     * R196 ItemArmor.getTotalArmorProtection（仅护甲部分）。
     * 注：穿刺只能穿透护甲部分，故与附魔保护分开计算。
     */
    @Unique
    private static float icpm$armorProtection(LivingEntity self) {
        float total = 0.0f;
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = self.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            int components = icpm$components(slot);
            int matProt = icpm$materialProtection(stack.getItem());
            if (matProt <= 0) {
                continue;
            }
            float multiplied = components * matProt / 24.0f;
            multiplied *= icpm$damageFactor(stack, self);
            total += multiplied;
        }
        return total;
    }

    /** 附魔保护（1.21.11 EnchantmentHelper.getDamageProtection，仅服务端有值） */
    @Unique
    private static float icpm$enchantProtection(LivingEntity self, DamageSource source) {
        if (self.level() instanceof ServerLevel sl) {
            return EnchantmentHelper.getDamageProtection(sl, self, source);
        }
        return 0.0f;
    }

    /**
     * R196 getTotalProtectionOfPotionEffects：药水保护折算为平板甲。
     *  - 抗性提升：+5×(amp+1)（R196 忠实特性，2026-09-26 用户+Infx 双核实；
     *    原版是按百分比减免，R196 改为线性平板甲）。
     *  - 火烧抗性 + 火属性伤害：+5×(amp+1)（原版火抗已使火伤免疫，此分支通常死代码，但忠实 R196）。
     *  - isAbsolute()（虚空/创造，对应 BYPASSES_EFFECTS）的伤害无视药水保护，返回 0。
     */
    @Unique
    private static float icpm$potionProtection(LivingEntity self, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return 0.0f;
        }
        float p = 0.0f;
        MobEffectInstance res = self.getEffect(MobEffects.RESISTANCE);
        if (res != null) {
            p += (res.getAmplifier() + 1) * 5.0f;
        }
        MobEffectInstance fr = self.getEffect(MobEffects.FIRE_RESISTANCE);
        if (fr != null && source.is(DamageTypeTags.IS_FIRE)) {
            p += (fr.getAmplifier() + 1) * 5.0f;
        }
        return p;
    }

    /**
     * 中性化原版 getDamageAfterMagicAbsorb 的抗性百分比减免。
     * R196 的抗性已在 {@code icpm$miteArmorAbsorb} 折算为平板甲，原版此处若再按百分比减免会双重减免。
     * 于 RETURN 处把原版的抗性乘算还原（÷ (25 − (amp+1)×5)/25），使返回值回到"护甲步骤已含平板甲"的量；
     * 该还原与 ShieldBlockHurtMixin 的格挡减半（同为乘法）可交换，故回调顺序无关。
     * 仅服务端执行，客户端原样返回。
     */
    @Inject(method = "getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("RETURN"), cancellable = true)
    private void icpm$undoVanillaResistance(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide()) {
            return;
        }
        // 原版 modifyAppliedDamage 仅对“既非 BYPASSES_EFFECTS、也非 BYPASSES_RESISTANCE”的伤害施加抗性百分比；
        // 这两类伤害原版未减免，故此处无需（也不应）撤销，否则会错误放大减伤。
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS) || source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
            return;
        }
        MobEffectInstance res = self.getEffect(MobEffects.RESISTANCE);
        if (res != null) {
            int i = res.getAmplifier() + 1;
            // 原版乘子 = (25 − (amp+1)×5)/25（0 级=0.8、1 级=0.6、2 级=0.4、3 级=0.2），与 1.21.11 modifyAppliedDamage 字节码一致
            float mult = (25.0f - (float) i * 5.0f) / 25.0f;
            if (mult > 0.0f && mult < 1.0f) {
                cir.setReturnValue(cir.getReturnValue() / mult);
            }
        }
    }

    /**
     * 穿刺护甲点扣减（R196 Damage.java:223 + EnchantmentHelper.getEnchantmentLevelFraction:51-56）：
     * piercing = levelFraction × 5.0f，其中 levelFraction = level / numLevels。
     * R196 piercing 附魔 numLevels=10（Enchantment.java:228）→ 满级减 5.0 点护甲。
     * Fabric piercing.json max_level=5（附魔系统级既定），故用 lvl/5 × 5.0 保持满级 5 点强度。
     * 返回要从护甲减去的点数（非比例）；无附魔/非玩家来源返回 0。
     */
    @Unique
    private static float icpm$piercePoints(DamageSource source) {
        net.minecraft.world.entity.Entity attacker = source.getDirectEntity();
        if (!(attacker instanceof net.minecraft.world.entity.player.Player player)) {
            return 0.0f;
        }
        ItemStack weapon = player.getMainHandItem();
        if (weapon.isEmpty()) {
            return 0.0f;
        }
        int lvl = name.icpm.common.ICPMEnchantEffects.level(player.level(), weapon, "piercing");
        if (lvl <= 0) {
            return 0.0f;
        }
        final int maxLevel = 5; // Fabric piercing.json max_level
        final float maxPiercePoints = 5.0f; // R196: levelFraction(满级=1) × 5.0
        return Math.min(1.0f, lvl / (float) maxLevel) * maxPiercePoints;
    }

    /** R196 ItemHelmet=5 / ItemCuirass=8 / ItemLeggings=7 / ItemBoots=4 */
    @Unique
    private static int icpm$components(EquipmentSlot slot) {
        if (slot == EquipmentSlot.HEAD) {
            return 5;
        }
        if (slot == EquipmentSlot.CHEST) {
            return 8;
        }
        if (slot == EquipmentSlot.LEGS) {
            return 7;
        }
        if (slot == EquipmentSlot.FEET) {
            return 4;
        }
        return 0;
    }

    /**
     * R196 ItemArmor.getMaterialProtection，按物品 id 前缀判定材质（ICPM 与原版盔甲统一覆盖；
     * 锁甲 −2）。⚠️ 不能引 ICPMItems 静态字段（类加载时序铁律），用注册表 id 字符串匹配。
     */
    @Unique
    private static int icpm$materialProtection(Item item) {
        if (item == null) {
            return 0;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(item);
        if (id == null) {
            return 0;
        }
        String p = id.getPath();
        if (p.startsWith("leather_")) {
            return 2;
        }
        if (p.startsWith("chainmail_")) {
            return 6; // 原版铁锁甲：8 − 2
        }
        if (p.startsWith("iron_chainmail_")) {
            return 6; // ICPM 铁锁甲
        }
        if (p.startsWith("copper_chainmail_")) {
            return 5; // 7 − 2
        }
        if (p.startsWith("gold_chainmail_")) {
            return 4; // 6 − 2
        }
        if (p.startsWith("silver_")) {
            return 7;
        }
        if (p.startsWith("copper_")) {
            return 7;
        }
        if (p.startsWith("ancient_metal_")) {
            return 8;
        }
        if (p.startsWith("mithril_")) {
            return 9;
        }
        if (p.startsWith("adamantium_")) {
            return 10;
        }
        if (p.startsWith("iron_")) {
            return 8;
        }
        if (p.startsWith("gold_")) {
            return 6;
        }
        if (p.startsWith("diamond_")) {
            return 8; // MITE 无钻石材质，视作铁
        }
        if (p.startsWith("netherite_")) {
            return 10; // MITE 无下界合金，视作顶级
        }
        return 0;
    }

    /** R196 ItemArmor.getDamageFactor：耐久损伤因子 */
    @Unique
    private static float icpm$damageFactor(ItemStack stack, LivingEntity owner) {
        if (owner != null && !(owner instanceof Player)) {
            return 0.5f;
        }
        int maxD = stack.getMaxDamage();
        if (maxD > 1 && stack.getDamageValue() >= maxD - 1) {
            return 0.0f; // 最后 1 点耐久：失去保护
        }
        float f = 2.0f - (float) stack.getDamageValue() / (float) maxD * 2.0f;
        if (f > 1.0f) {
            f = 1.0f;
        }
        return f;
    }
}
