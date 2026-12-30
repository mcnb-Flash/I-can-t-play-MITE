package name.icpm.feature.armor;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;

/**
 * ICPM 护甲耐久随机分摊（R196 忠实移植）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，InventoryPlayer.java:610-641）：
 * <pre>
 * public void tryDamageArmor(DamageSource damage_source, float amount, EntityDamageResult result) {
 *     if (!player.isWearingDamageableItems(true) || player.inCreativeMode()) return;
 *     if (damage_source != null &amp;&amp; damage_source.isUnblockable()) return;
 *     if ((amount_remaining = (int) amount) &lt; 1) amount_remaining = 1;
 *     while (amount_remaining &gt; 0 &amp;&amp; player.isWearingDamageableItems(true)) {
 *         int armor_index = player.rand.nextInt(armorInventory.length);
 *         ItemStack item_stack = armorInventory[armor_index];
 *         if (item_stack != null &amp;&amp; item_stack.getItem() instanceof ItemArmor) {
 *             int portion = (getNumberOfArmorPiecesEquipped() == 1)
 *                         ? amount_remaining : player.rand.nextInt(amount_remaining) + 1;
 *             result.applyArmorDamageResult(item_stack.tryDamageItem(damage_source, portion, player));
 *             if (item_stack.stackSize == 0) armorInventory[armor_index] = null;
 *             amount_remaining -= portion;
 *         } else {
 *             amount_remaining -= player.rand.nextInt(amount_remaining) + 1;
 *         }
 *     }
 * }
 * </pre>
 *
 * <p><b>与原版的本质差异</b>：1.12.2 的 {@code EntityLivingBase.damageArmor(float)} 按
 * 「各件最大耐久占比」把伤害<b>按比例</b>摊到每件护甲上；R196 则是把「护甲吸收的伤害」
 * 当作一个<b>耐久池</b>，<b>随机</b>挑一件护甲、<b>随机</b>分配一部分（1..剩余）耐久，
 * 反复分配直到池子分完 —— 池子分完时总耐久损耗恰好等于池大小（与原版的比例摊分不同）。
 *
 * <p><b>1.12.2 口径</b>：
 * <ul>
 *   <li>耐久池 = 护甲实际吸收的伤害 = min(护甲防护值(不含附魔), 本次伤害)，R196 同款
 *       （{@code amount_dealt_to_armor = min(getProtectionFromArmor(source,false), amount)}）；</li>
 *   <li>只对<b>玩家</b>生效（R196 的 {@code InventoryPlayer} 即玩家护甲栏）；生物仍走原版分摊；</li>
 *   <li>创造模式、无可损坏护甲、unblockable 伤害 → 放行原版（R196 同款早退）。</li>
 * </ul>
 */
public final class ICPMArmorDurabilityHooks {

    private ICPMArmorDurabilityHooks() {
    }

    /**
     * 按 R196 规则把耐久随机分摊到玩家的护甲上。
     *
     * @return true = 已按 R196 分摊（调用方应取消原版分摊）；false = 应放行原版
     */
    public static boolean applyR196Durability(EntityPlayer player, float amount, DamageSource source) {
        if (player == null || player.world == null || player.world.isRemote) {
            return false;
        }
        // R196：创造模式不扣护甲耐久
        if (player.isCreative()) {
            return false;
        }
        // R196：unblockable 伤害不扣护甲耐久
        if (source != null && source.isUnblockable()) {
            return false;
        }
        ItemStack[] armor = player.inventory.armorInventory.toArray(new ItemStack[4]);
        int equipped = countArmorPieces(armor);
        if (equipped == 0) {
            return false;   // 无护甲 → 放行（原版此时也不会扣）
        }
        // 耐久池 = 护甲吸收的伤害（R196：min(护甲防护(不含附魔), 伤害)）
        float protection = ICPMArmorValueHooks.getTotalArmorProtection(player, source, false);
        int remaining = (int) Math.min(protection, amount);
        if (remaining < 1) {
            remaining = 1;
        }
        java.util.Random rng = player.getRNG();
        int guard = 0;
        while (remaining > 0 && guard++ < 64) {
            int index = rng.nextInt(armor.length);
            ItemStack stack = armor[index];
            if (stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemArmor) {
                int portion = (equipped == 1) ? remaining : rng.nextInt(remaining) + 1;
                stack.damageItem(portion, player);
                if (stack.isEmpty()) {
                    player.inventory.armorInventory.set(index, ItemStack.EMPTY);
                }
                remaining -= portion;
            } else {
                remaining -= rng.nextInt(remaining) + 1;
            }
        }
        return true;
    }

    /** R196 getNumberOfArmorPiecesEquipped */
    public static int countArmorPieces(ItemStack[] armor) {
        int n = 0;
        for (ItemStack stack : armor) {
            if (stack != null && !stack.isEmpty() && stack.getItem() instanceof ItemArmor) {
                n++;
            }
        }
        return n;
    }
}
