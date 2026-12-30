package name.icpm.feature.cubic;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 胶质体与玩家的接触效果。
 *
 * <p>对应 R196 的两个点：
 * <ul>
 *   <li>{@code EntityPlayer.collided_with_gelatinous_cube}（{@code EntityPlayer.java:174,749,1599}）——
 *       被胶质体贴住时移动速度 ×0.4。R196 是每 tick 在 {@code onUpdate} 里先清 false、
 *       由 {@code EntityCubic.onCollideWithPlayer_} 置 true，再由 {@code moveEntityWithHeading} 读取。
 *       1.12.2 的 {@code EntityPlayer} 加不了字段，这里改用「记录最后一次接触的 world tick +
 *       当 tick 有效」的弱引用表，语义等价（每 tick 自然过期）。</li>
 *   <li>{@code EntityPlayer.dealDamageToInventory}（{@code EntityPlayer.java:2758} →
 *       {@code InventoryPlayer.takeDamage:879}）—— 主背包逐件按概率腐蚀，
 *       护甲概率 ×5。</li>
 * </ul>
 */
public final class ICPMGelatinousContact {

    private static final Map<EntityPlayer, Long> LAST_CONTACT_TICK = new WeakHashMap<>();

    private ICPMGelatinousContact() {
    }

    /** R196 {@code player.collided_with_gelatinous_cube = true}。 */
    public static void setCollided(EntityPlayer player, boolean collided) {
        if (player == null || player.world == null) {
            return;
        }
        if (collided) {
            LAST_CONTACT_TICK.put(player, player.world.getTotalWorldTime());
        } else {
            LAST_CONTACT_TICK.remove(player);
        }
    }

    /** 本 tick 是否仍被判为「粘在胶质体上」。 */
    public static boolean isCollided(EntityPlayer player) {
        if (player == null || player.world == null) {
            return false;
        }
        Long tick = LAST_CONTACT_TICK.get(player);
        return tick != null && tick == player.world.getTotalWorldTime();
    }

    /**
     * R196 {@code InventoryPlayer.takeDamage(damageSource, chancePerItem, amount, includeWorn)}：
     * {@code InventoryPlayer.java:879}。
     *
     * <p>主背包每格按 {@code chancePerItem} 逐件判定；护甲按 {@code chancePerItem × 5}。
     * 1.12.2 没有 {@code getScaledDamage}（按物品材质缩放），沿用本工程既有
     * {@code ICPMSlimeCorrosionHooks} 已确定的口径：工具 100 点/件、护甲 2 点/件。</p>
     */
    public static boolean damagePlayerInventory(EntityPlayer player, float chancePerItem, float amount) {
        if (player.world.isRemote || player.capabilities.isCreativeMode) {
            return false;
        }
        InventoryPlayer inv = player.inventory;
        boolean damaged = false;

        for (int i = 0; i < inv.mainInventory.size(); ++i) {
            ItemStack stack = inv.mainInventory.get(i);
            if (stack.isEmpty() || !stack.isItemStackDamageable()) {
                continue;
            }
            if (player.getRNG().nextFloat() < chancePerItem) {
                stack.damageItem(100, player);
                damaged = true;
            }
        }

        float armorChance = chancePerItem * 5.0F;
        for (EntityEquipmentSlot slot : new EntityEquipmentSlot[]{
                EntityEquipmentSlot.HEAD, EntityEquipmentSlot.CHEST,
                EntityEquipmentSlot.LEGS, EntityEquipmentSlot.FEET}) {
            ItemStack stack = player.getItemStackFromSlot(slot);
            if (stack.isEmpty() || !stack.isItemStackDamageable()) {
                continue;
            }
            if (player.getRNG().nextFloat() < armorChance) {
                stack.damageItem(2, player);
                damaged = true;
            }
        }
        return damaged;
    }
}
