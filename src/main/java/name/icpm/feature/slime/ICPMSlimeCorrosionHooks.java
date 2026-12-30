package name.icpm.feature.slime;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;

/**
 * 史莱姆/果冻腐蚀 —— R196 忠实移植（EntityGelatinousCube#405 / EntityCubic#361,381 /
 * InventoryPlayer#878,896 / Item#1707）。
 *
 * <p>1.12.2 只有原版绿史莱姆（无 R196 自定义果冻实体），故类型倍率 M = 1。
 * R196 类型倍率：绿史莱姆 1 / 黄果冻 2 / 红团块 3 / 灰软泥 3 / 黑布丁 4（自定义实体尚未移植，仅取 1）。
 *
 * <pre>
 * 1) 你近战打到史莱姆 → 腐蚀手持物：每次扣耐久 100 × M
 * 2) 史莱姆打到你：
 *    - 主背包每件触发概率 0.05 × S（S=史莱姆尺寸），触发后工具扣 100 × S × M
 *    - 护甲每件触发概率 0.25 × S，触发后护甲扣 2 × S × M
 * </pre>
 *
 * <p>注入点：EntityLivingBase.attackEntityFrom(DamageSource, float) 的 HEAD（1.12.2 无 hurtServer）。
 */
public final class ICPMSlimeCorrosionHooks {

    private ICPMSlimeCorrosionHooks() {
    }

    /** 类型倍率（1.12.2 仅原版史莱姆，M=1） */
    public static int typeMultiplier(EntitySlime slime) {
        return 1;
    }

    /** 主背包腐蚀触发概率 = 0.05 × 史莱姆尺寸 */
    public static float mainChance(int size) {
        return 0.05F * size;
    }

    /** 护甲腐蚀触发概率 = 0.25 × 史莱姆尺寸 */
    public static float armorChance(int size) {
        return 0.25F * size;
    }

    /** 工具腐蚀扣耐久 = 100 × 尺寸 × 倍率 */
    public static int toolDamage(int size, int multiplier) {
        return 100 * size * multiplier;
    }

    /** 护甲腐蚀扣耐久 = 2 × 尺寸 × 倍率 */
    public static int armorDamage(int size, int multiplier) {
        return 2 * size * multiplier;
    }

    public static void onAttackEntityFrom(EntityLivingBase victim, DamageSource source, float amount) {
        if (victim.world.isRemote) {
            return;
        }
        // 1) 近战打史莱姆 → 腐蚀手持物
        if (victim instanceof EntitySlime && source.getImmediateSource() instanceof EntityPlayer) {
            EntitySlime slime = (EntitySlime) victim;
            EntityPlayer attacker = (EntityPlayer) source.getImmediateSource();
            ItemStack held = attacker.getHeldItemMainhand();
            if (!held.isEmpty() && held.isItemStackDamageable()) {
                held.damageItem(toolDamage(slime.getSlimeSize(), typeMultiplier(slime)), attacker);
            }
            return;
        }
        // 2) 史莱姆打你 → 腐蚀背包与护甲
        if (victim instanceof EntityPlayer && source.getImmediateSource() instanceof EntitySlime) {
            EntitySlime slime = (EntitySlime) source.getImmediateSource();
            int size = slime.getSlimeSize();
            int m = typeMultiplier(slime);
            if (size <= 0) {
                return;
            }
            EntityPlayer player = (EntityPlayer) victim;
            java.util.Random rng = victim.getRNG();
            // 主背包 36 格：每件 0.05×S 概率，触发扣 100×S×M
            for (int i = 0; i < player.inventory.mainInventory.size(); i++) {
                ItemStack stack = player.inventory.mainInventory.get(i);
                if (!stack.isEmpty() && stack.isItemStackDamageable()
                        && rng.nextFloat() < mainChance(size)) {
                    stack.damageItem(toolDamage(size, m), player);
                }
            }
            // 护甲 4 格：每件 0.25×S 概率，触发扣 2×S×M
            for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{
                    EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST,
                    EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET}) {
                ItemStack stack = player.getItemStackFromSlot(slot);
                if (!stack.isEmpty() && stack.isItemStackDamageable()
                        && rng.nextFloat() < armorChance(size)) {
                    stack.damageItem(armorDamage(size, m), player);
                }
            }
        }
    }
}
