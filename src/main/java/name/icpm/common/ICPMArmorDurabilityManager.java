package name.icpm.common;

import name.icpm.common.ICPMEnchantEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.ArrayList;
import java.util.List;

/**
 * ICPM 护甲耐久管理器（Forge 1.20.1，纯 Java）。
 *
 * <p>护甲挨打扣耐久：耐久池 = min(伤害, 护甲防护值)（至少 1）→ 随机分摊到各护甲件 →
 * 单件按耐久附魔每点独立判定减免（I~V 约 15%~75%）。护甲通常保到 1 耐久不直接爆。
 * 由 Kotlin 版本迁移而来；原 object 方法，Java 侧以 {@link #INSTANCE} 调用。
 */
public final class ICPMArmorDurabilityManager {

    public static final ICPMArmorDurabilityManager INSTANCE = new ICPMArmorDurabilityManager();

    private ICPMArmorDurabilityManager() {
    }

    /** 计算护甲总耐久：部件数 × 材质耐久系数 × 2（锁甲不乘 2）。 */
    public int calculateArmorDurability(float materialDurability, boolean isChainmail) {
        int multiplier = isChainmail ? 1 : 2;
        return (int) (materialDurability * multiplier);
    }

    /** 处理护甲耐久消耗。@return 是否成功处理 */
    public boolean handleArmorDurabilityDamage(Player player, float damage) {
        List<EquipmentSlot> armorPieces = getWornArmorPieces(player);
        if (armorPieces.isEmpty()) {
            return false;
        }
        float totalArmorValue = calculateTotalArmorValue(player);
        int durabilityPool = Math.max(Math.min((int) damage, (int) totalArmorValue), 1);
        distributeDurabilityDamage(player, armorPieces, durabilityPool);
        return true;
    }

    private List<EquipmentSlot> getWornArmorPieces(Player player) {
        List<EquipmentSlot> armorSlots = new ArrayList<>();
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        for (EquipmentSlot slot : slots) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty() && stack.isDamageableItem()) {
                armorSlots.add(slot);
            }
        }
        return armorSlots;
    }

    private float calculateTotalArmorValue(Player player) {
        return (float) player.getAttributeValue(Attributes.ARMOR);
    }

    private void distributeDurabilityDamage(Player player, List<EquipmentSlot> armorPieces, int durabilityPool) {
        if (armorPieces.isEmpty() || durabilityPool <= 0) {
            return;
        }
        if (armorPieces.size() == 1) {
            applyDurabilityDamageToPiece(player, armorPieces.get(0), durabilityPool);
            return;
        }
        int remainingPool = durabilityPool;
        while (remainingPool > 0) {
            EquipmentSlot randomSlot = armorPieces.get(player.getRandom().nextInt(armorPieces.size()));
            applyDurabilityDamageToPiece(player, randomSlot, 1);
            remainingPool--;
        }
    }

    private void applyDurabilityDamageToPiece(Player player, EquipmentSlot slot, int damage) {
        ItemStack stack = player.getItemBySlot(slot);
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return;
        }
        int unbreakingLevel = getUnbreakingLevel(stack);
        int actualDamage = calculateActualDurabilityDamage(stack, damage, unbreakingLevel, player);

        // 耐力附魔（R196）：护甲耐久损耗 ×(1-0.2×级)，至少保留 1 点（1.20.1 无 processDurabilityChange，
        // 故在此处直接施加，等价于 Fabric 端 ICPMArmorDurabilityMixin 对护甲件的减免）。
        int endurance = ICPMEnchantEffects.INSTANCE.level(player.level(), stack, "endurance");
        if (endurance > 0 && actualDamage > 1) {
            actualDamage = Math.max(1, (int) (actualDamage * (1.0f - 0.2f * endurance)));
        }

        int currentDurability = stack.getDamageValue();
        int maxDurability = stack.getMaxDamage();
        if (currentDurability + actualDamage < maxDurability) {
            // 1.20.1 hurtAndBreak(int, LivingEntity, Consumer)（无 EquipmentSlot 版；栈即护甲件本身）
            stack.hurtAndBreak(actualDamage, player, p -> {
            });
        } else {
            stack.setDamageValue(maxDurability - 1); // 保留至少 1 点
        }
    }

    private int getUnbreakingLevel(ItemStack stack) {
        return EnchantmentHelper.getItemEnchantmentLevel(Enchantments.UNBREAKING, stack);
    }

    private int calculateActualDurabilityDamage(ItemStack stack, int baseDamage, int unbreakingLevel, Player player) {
        if (unbreakingLevel <= 0) {
            return baseDamage;
        }
        float reductionChance = Math.min(unbreakingLevel * 0.15f, 0.75f);
        int actualDamage = 0;
        for (int i = 0; i < baseDamage; i++) {
            if (player.getRandom().nextFloat() >= reductionChance) {
                actualDamage++;
            }
        }
        return Math.max(actualDamage, 1);
    }

    /**
     * 护甲防护衰减：耐久 < 50% 后线性衰减；仅剩 1 点耐久时防护按 0。
     */
    public float calculateArmorProtectionReduction(ItemStack stack) {
        if (stack.isEmpty() || !stack.isDamageableItem()) {
            return 1.0f;
        }
        int currentDurability = stack.getDamageValue();
        int maxDurability = stack.getMaxDamage();
        if (currentDurability >= maxDurability - 1) {
            return 0.0f;
        }
        float durabilityPercentage = 1.0f - (float) currentDurability / (float) maxDurability;
        if (durabilityPercentage >= 0.5f) {
            return 1.0f;
        }
        return durabilityPercentage * 2.0f;
    }
}
