package name.icpm.mixin;

import name.icpm.common.ICPMEnchantEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;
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
 *   totalProtection = Σ(部件数 × 材质保护 ÷ 24 × 耐久损伤因子) + 附魔保护 + 药水保护
 *   reduced = max(amount - totalProtection, 1)
 * </pre>
 *
 * <p>适配 1.20.1：
 * <ul>
 *   <li>附魔保护用 {@code EnchantmentHelper.getDamageProtection(Iterable, DamageSource)}（2 参，无 ServerLevel）。</li>
 *   <li>抗性提升字段为 {@code MobEffects.DAMAGE_RESISTANCE}（非 1.21 的 RESISTANCE）。</li>
 *   <li>物品 id 用 {@code ForgeRegistries.ITEMS.getKey}（覆盖 mod 物品），返回 ResourceLocation。</li>
 * </ul>
 *
 * <p>注入点 {@code LivingEntity.getDamageAfterArmorAbsorb(DamageSource, float)} HEAD cancel 完全接管；
 * 原版 getDamageAfterMagicAbsorb 的百分比抗性经 icpm$undoVanillaResistance（RETURN）中性化，避免重复减免；
 * ShieldBlockHurtForgeMixin 在该方法 RETURN 的格挡减半不受影响（与还原除算可交换）。
 */
@Mixin(LivingEntity.class)
public abstract class ICPMArmorValueForgeMixin {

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
        float protection = armorProt * icpm$pierceFactor(source) + icpm$enchantProtection(self, source) + icpm$potionProtection(self, source);
        float reduced = Math.max(amount - protection, 1.0f);
        cir.setReturnValue(reduced);
        cir.cancel();
    }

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

    @Unique
    private static float icpm$enchantProtection(LivingEntity self, DamageSource source) {
        return EnchantmentHelper.getDamageProtection(self.getArmorSlots(), source);
    }

    @Unique
    private static float icpm$potionProtection(LivingEntity self, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS)) {
            return 0.0f;
        }
        float p = 0.0f;
        MobEffectInstance res = self.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (res != null) {
            p += (res.getAmplifier() + 1) * 5.0f;
        }
        MobEffectInstance fr = self.getEffect(MobEffects.FIRE_RESISTANCE);
        if (fr != null && source.is(DamageTypeTags.IS_FIRE)) {
            p += (fr.getAmplifier() + 1) * 5.0f;
        }
        return p;
    }

    @Inject(method = "getDamageAfterMagicAbsorb(Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("RETURN"), cancellable = true)
    private void icpm$undoVanillaResistance(DamageSource source, float amount, CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide()) {
            return;
        }
        if (source.is(DamageTypeTags.BYPASSES_EFFECTS) || source.is(DamageTypeTags.BYPASSES_RESISTANCE)) {
            return;
        }
        MobEffectInstance res = self.getEffect(MobEffects.DAMAGE_RESISTANCE);
        if (res != null) {
            int i = res.getAmplifier() + 1;
            // 原版乘子 = (25 − (amp+1)×5)/25（0 级=0.8、1 级=0.6、2 级=0.4、3 级=0.2）
            float mult = (25.0f - (float) i * 5.0f) / 25.0f;
            if (mult > 0.0f && mult < 1.0f) {
                cir.setReturnValue(cir.getReturnValue() / mult);
            }
        }
    }

    @Unique
    private static float icpm$pierceFactor(DamageSource source) {
        net.minecraft.world.entity.Entity attacker = source.getDirectEntity();
        if (!(attacker instanceof Player player)) {
            return 1.0f;
        }
        ItemStack weapon = player.getMainHandItem();
        if (weapon.isEmpty()) {
            return 1.0f;
        }
        int lvl = ICPMEnchantEffects.INSTANCE.level(player.level(), weapon, "piercing");
        if (lvl <= 0) {
            return 1.0f;
        }
        return Math.max(0.0f, 1.0f - Math.min(1.0f, lvl * 0.2f));
    }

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

    @Unique
    private static int icpm$materialProtection(Item item) {
        if (item == null) {
            return 0;
        }
        ResourceLocation id = ForgeRegistries.ITEMS.getKey(item);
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
