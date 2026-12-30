package name.icpm.feature.reach;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.server.management.PlayerInteractionManager;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;

/**
 * ICPM 玩家交互距离（R196 reach 限制）的 ASM 钩子体。
 *
 * 对应 1.20.1/Fabric 端 {@code PlayerReachMixin}（clamp blockInteractionRange /
 * entityInteractionRange + attack 入口的近战距离闸门）。
 *
 * <p><b>R196 数值</b>（Fabric 端同源）：方块 reach 2.75、实体交互 reach 2.5、近战 1.5；
 * 手持工具/武器额外 +0.75；创造/旁观模式不限制。
 *
 * <p><b>1.12.2 差异</b>：
 * <ul>
 *   <li>1.12.2 只有**单一 reach**（{@code PlayerInteractionManager.getBlockReachDistance()}，
 *       客户端准星与方块/实体交互都用它）→ 按方块值 2.75 钳制；</li>
 *   <li>近战闸门：1.12.2 没有 1.21 的 {@code Player.attack} 钩子语境，
 *       改注入 {@code EntityPlayer.attackTargetEntityWithCurrentItem(Entity)} 入口，
 *       按「视线点到目标 AABB 的最近距离 ≤ reach」判定（与 Fabric 端同一套数学）。</li>
 * </ul>
 */
public final class ICPMPlayerReachHooks {

    /** R196 方块 reach 基础 */
    private static final double BLOCK_REACH_LIMIT = 2.75D;

    /** R196 实体右键交互 reach 基础 */
    private static final double INTERACT_REACH_LIMIT = 2.5D;

    /** R196 近战攻击 reach 基础 */
    private static final double MELEE_REACH_LIMIT = 1.5D;

    /** R196 ItemTool 系（剑/斧/镐等）reach bonus */
    private static final double WEAPON_REACH_BONUS = 0.75D;

    public ICPMPlayerReachHooks() {
    }

    /** 创造/旁观不限制（R196 同） */
    private static boolean creativeOrSpectator(EntityPlayer self) {
        return self.isCreative() || self.isSpectator();
    }

    /** 主手是否携带武器（正攻击伤害修饰）——1.12.2 用类判定（剑/工具） */
    private static boolean hasWeaponBonus(EntityPlayer self) {
        ItemStack stack = self.getHeldItemMainhand();
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        return stack.getItem() instanceof ItemSword || stack.getItem() instanceof ItemTool;
    }

    /**
     * 钩子（RETURN_MODIFY，注入 PlayerInteractionManager.getBlockReachDistance()）：
     * {@code (实例, double 原值) -> double 新值}（wide 返回走全新局部槽路径）
     */
    public static double onGetBlockReach(PlayerInteractionManager self, double original) {
        if (self == null || self.player == null) {
            return original;
        }
        // 1.12.2 的 PlayerInteractionManager.player 是 public 字段（无 getPlayer()）
        EntityPlayer player = self.player;
        if (creativeOrSpectator(player)) {
            return original; // 创造/旁观不限制
        }
        double limit = BLOCK_REACH_LIMIT + (hasWeaponBonus(player) ? WEAPON_REACH_BONUS : 0.0D);
        return Math.min(original, limit);
    }

    /**
     * 钩子（HEAD_CANCEL_IF，注入 EntityPlayer.attackTargetEntityWithCurrentItem(Entity)）：
     * true = 取消本次攻击（超出 R196 近战距离）。
     */
    public static boolean onAttack(EntityPlayer self, Entity target) {
        if (self == null || target == null || creativeOrSpectator(self)) {
            return false;
        }
        double reach = MELEE_REACH_LIMIT + (hasWeaponBonus(self) ? WEAPON_REACH_BONUS : 0.0D);
        return distanceToAabb(self.getPositionEyes(1.0F), target.getEntityBoundingBox()) > reach;
    }

    /** 视线点到 AABB 的最近距离（Fabric 端同一套数学） */
    public static double distanceToAabb(Vec3d eye, AxisAlignedBB box) {
        if (eye == null || box == null) {
            return 0.0D;
        }
        double nx = Math.max(box.minX - eye.x, Math.max(0.0D, eye.x - box.maxX));
        double ny = Math.max(box.minY - eye.y, Math.max(0.0D, eye.y - box.maxY));
        double nz = Math.max(box.minZ - eye.z, Math.max(0.0D, eye.z - box.maxZ));
        return Math.sqrt(nx * nx + ny * ny + nz * nz);
    }

    /** R196 实体交互 reach（1.12.2 单一 reach 语境下的参考值，供自检与后续实体判定复用） */
    public static double getInteractReachLimit() {
        return INTERACT_REACH_LIMIT;
    }
}
