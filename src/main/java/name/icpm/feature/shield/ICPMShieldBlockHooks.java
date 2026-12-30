package name.icpm.feature.shield;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.util.DamageSource;

/**
 * ICPM 盾牌格挡的纯逻辑（mixin 只做注入转发，逻辑集中于此）。
 *
 * <p><b>口径来源（1.21.11 树 ShieldBlockHurtMixin，逐条对照移植）</b>：
 * <ul>
 *   <li>格挡判定 = 玩家正在使用装盾工具（isHandActive + 装盾标记）;</li>
 *   <li>格挡减半：{@code reduced = max(原伤害 / 2, 1)}（R196 {@code amount /= 2} 下限 1）;</li>
 *   <li>格挡时工具扣耐久：{@code cost = (int)(reduced × 攻击衰减率)}
 *       （1.21.11：{@code (int)(reduced * ICPMToolProperties.getAttackDecayRate(tool))}）;</li>
 *   <li>排除：无视寻常护甲的伤害（1.21.11 {@code DamageTypeTags.BYPASSES_ARMOR}）与投射物
 *       （{@code IS_PROJECTILE}）不被格挡；</li>
 *   <li>不免疫击退：本模块不触碰击退逻辑。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异（记录在案，非跳过）</b>：
 * <ul>
 *   <li>1.12.2 无 DataComponent → 装盾标记走 NBT（{@link ICPMShieldAttach}）;</li>
 *   <li>1.21.11 用 {@code LivingEntity.isBlocking()}（useAnimation==BLOCK）作格挡姿态；
 *       1.12.2 的对应物 {@code isActiveItemStackBlocking()} 同样由
 *       {@code getItemUseAction()==BLOCK} 驱动，但原版盾路径会把伤害**完全归零**
 *       （{@code EntityLivingBase.attackEntityFrom}：{@code canBlockDamageSource} 为真时
 *       {@code damageShield(amount); amount = 0}）→ 会把我们的减半吞掉。
 *       <b>故 1.12.2 不让 getItemUseAction 返回 BLOCK</b>（返回 NONE），
 *       格挡判定改由本类 {@code isBlockingWithShield} 自建（isHandActive + NBT 标记），
 *       与 1.21.11 的 {@code isBlockingWithShield} 判定逻辑同构；代价：无格挡抬手姿态动画。</li>
 *   <li>攻击衰减率：1.21.11 取 ICPM 工具树 ToolType（剑 0.5 / 镐斧锹 1.0 / 锄 2.0 / 短棒棍 0.25…）；
 *       1.12.2 树无 ICPM 自定义工具，按 R196 同源值映射原版五类工具。</li>
 * </ul>
 */
public final class ICPMShieldBlockHooks {

    private ICPMShieldBlockHooks() {
    }

    /** 玩家是否正用装盾工具格挡（且来源可被格挡）。对应 1.21.11 isBlockingWithShield。 */
    public static boolean isBlockingWithShield(EntityPlayer player, DamageSource source) {
        if (player == null || !player.isHandActive()) {
            return false;
        }
        ItemStack useItem = player.getActiveItemStack();
        if (useItem == null || useItem.isEmpty() || !ICPMShieldAttach.has(useItem)) {
            return false;
        }
        // 无视寻常护甲的伤害（如摔落/虚空）不被格挡（1.21.11: DamageTypeTags.BYPASSES_ARMOR；
        // 1.12.2 对应 isUnblockable()——setDamageBypassesArmor 置位，javap 实证）
        if (source != null && source.isUnblockable()) {
            return false;
        }
        // 不挡箭（1.21.11: DamageTypeTags.IS_PROJECTILE；1.12.2 对应 isProjectile()）
        if (source != null && source.isProjectile()) {
            return false;
        }
        return true;
    }

    /**
     * 攻击衰减率（R196 getBaseDecayRateForAttackingEntity 的 1.12.2 原版工具映射）。
     *
     * <p>1.21.11 的 ToolType 值（R196 逐项核对）：SWORD 0.5 / PICKAXE·AXE·SHOVEL 1.0 / HOE 2.0 /
     * DAGGER·KNIFE 0.5 / CLUB·CUDGEL 0.25 / BATTLE_AXE 0.75 / SCYTHE 4.0…
     * 1.12.2 树只有原版五类工具（无 ICPM 自定义工具树），故只映射这五类。
     */
    public static float getAttackDecayRate(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0.0F;
        }
        Item item = stack.getItem();
        if (item instanceof ItemSword) {
            return 0.5F;   // R196 ItemSword
        }
        if (item instanceof ItemHoe) {
            return 2.0F;   // R196 ItemHoe
        }
        if (item instanceof ItemTool) {
            return 1.0F;   // R196 ItemPickaxe/ItemAxe/ItemShovel
        }
        return 0.0F;
    }

    /**
     * 格挡时对装盾工具扣耐久（1.21.11 applyBlockDurability 逐条对照）。
     *
     * <p>{@code cost = (int)(reduced * attackDecayRate)}；cost &le; 0 不扣。
     * 1.21.11 用 {@code tool.hurtAndBreak(cost, player, slot)}，
     * 1.12.2 对应 {@code ItemStack.damageItem(int, EntityLivingBase)}。
     */
    public static void applyBlockDurability(EntityPlayer player, ItemStack tool, float reduced) {
        if (player == null || tool == null || tool.isEmpty()) {
            return;
        }
        float rate = getAttackDecayRate(tool);
        int cost = (int) (reduced * rate);
        if (cost <= 0) {
            return;
        }
        tool.damageItem(cost, player);
    }

    /**
     * R196 承伤（含护甲 + 抗性）后再叠加装盾工具格挡减半。
     * 供 {@code ICPMPlayerDamageMixin} 在 {@code EntityPlayer.damageEntity} 的
     * {@code ISpecialArmor.ArmorProperties.applyArmor} 调用点整体接管玩家受伤。
     *
     * <p>顺序：R196 线性减伤（护甲 + 抗性）→ 若正格挡中则 {@code max(剩伤 / 2, 1)} 并扣工具耐久。
     * 与 1.21.11 端 ShieldBlockHurtMixin（护甲 + 魔抗后减半）口径一致。
     */
    public static float computeR196DamageWithShield(EntityLivingBase self, DamageSource source, float amount) {
        float dmg = name.icpm.feature.armor.ICPMArmorValueHooks.computeR196Damage(self, source, amount);
        if (dmg > 0.0F && self instanceof EntityPlayer && !self.world.isRemote
                && isBlockingWithShield((EntityPlayer) self, source)) {
            float blocked = Math.max(dmg / 2.0F, 1.0F);
            applyBlockDurability((EntityPlayer) self, ((EntityPlayer) self).getActiveItemStack(), blocked);
            return blocked;
        }
        return dmg;
    }
}
