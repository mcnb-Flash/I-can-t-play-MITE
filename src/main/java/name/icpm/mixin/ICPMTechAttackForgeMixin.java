package name.icpm.mixin;

import name.icpm.common.ICPMConfig;
import name.icpm.common.ICPMFoodStats;
import name.icpm.common.ICPMWorldEvil;
import name.icpm.item.ICPMToolProperties;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 近战攻击结算出口：R196 三项校正。
 *
 * 全部落在 vanilla/ICPM 最终结算点
 * {@code Player.attack(Entity)} → {@code Entity.hurt(DamageSource, float)}：
 *
 * <ol>
 *   <li><b>R196 工具攻击伤害校准（P2-9）</b>：R196 最终近战伤害 =
 *       玩家基础 1.0 + {@code ItemTool.getCombinedDamageVsEntity()}
 *       (= {@code getBaseDamageVsEntity()} + {@code Material.getDamageVsEntity()})。
 *       ICPM 自注册工具已在注册参数上校准到 R196 基准值；<b>原版工具</b>
 *       （copper / iron / gold / diamond 镐斧锹锄剑）由 vanilla 属性修饰决定，
 *       无法改注册参数，只能在出口补偿差值 {@code R196 目标 − 当前 ATTACK_DAMAGE}。</li>
 *   <li><b>技术不佳</b>：ICPM 自创机制，近战伤害 ×(1 − 0.25×档)。</li>
 *   <li><b>弱击（canOnlyPerformWeakStrike）</b>：R196 未持工具
 *       （{@code preventsHandDamage()} = ItemTool ∪ stick ∪ bone）且
 *       （生命 &lt; 2 ‖ 无食物能量 ‖ 攻击属性 &lt; 1）时，近战只击退、不造成伤害。</li>
 * </ol>
 *
 * 1.20.1 适配差异：
 * - 出口为 {@code Entity.hurt}（非 1.21 的 {@code hurtOrSimulate}）。
 * - {@code Player.attack} 对「非生物」走 {@code Entity.hurt}、对「生物」走
 *   {@code LivingEntity.hurt}，两者都重定向以保证所有近战目标吃校正。
 * - 各 ICPM 子系统均为 Kotlin object，Java 走 INSTANCE.xxx。
 */
@Mixin(Player.class)
public abstract class ICPMTechAttackForgeMixin {

    @Redirect(
            method = "attack",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 1)
    private boolean icpm$reduceMeleeDamageEntity(Entity target, DamageSource source, float amount) {
        return icpm$applyMelee(target, source, amount);
    }

    @Redirect(
            method = "attack",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 1)
    private boolean icpm$reduceMeleeDamageLiving(net.minecraft.world.entity.LivingEntity target, DamageSource source, float amount) {
        return icpm$applyMelee(target, source, amount);
    }

    /**
     * 统一的近战伤害校正逻辑（被两条 redirect 共用）。
     */
    @Unique
    private boolean icpm$applyMelee(Entity target, DamageSource source, float amount) {
        Player self = (Player) (Object) this;

        // ③ R196 弱击：只击退、不造成伤害
        if (amount > 0.0f && icpm$canOnlyPerformWeakStrike(self)) {
            icpm$applyWeakStrikeKnockback(target, self);
            return true;
        }

        if (amount <= 0.0f) {
            return target.hurt(source, amount);
        }

        // ① R196 工具攻击伤害校准
        float adjusted = amount + icpm$r196AttackDelta(self);

        // ② ICPM 自创：技术不佳
        float factor = ICPMWorldEvil.INSTANCE.penaltyFactor();
        if (factor > 0.0f && factor < 1.0f) {
            adjusted *= factor;
        }
        return target.hurt(source, adjusted);
    }

    /**
     * R196 目标攻击修饰 − 1.20.1 当前攻击修饰。仅对手持工具成立，其余返回 0。
     */
    @Unique
    private float icpm$r196AttackDelta(Player self) {
        ItemStack stack = self.getMainHandItem();
        if (stack.isEmpty()) {
            return 0.0f;
        }
        if (ICPMToolProperties.INSTANCE.getToolCategory(stack) == null) {
            return 0.0f;
        }
        float target = ICPMToolProperties.INSTANCE.getR196AttackDamageModifier(stack);
        float current = ICPMToolProperties.INSTANCE.getCurrentAttackDamageModifier(stack);
        return target - current;
    }

    /**
     * R196 {@code EntityPlayer.canOnlyPerformWeakStrike()}：
     * {@code !isHoldingItemThatPreventsHandDamage() && (health < 2 || !hasFoodEnergy() || attackDamage < 1)}。
     * {@code preventsHandDamage()} = {@code Item instanceof ItemTool || stick || bone}。
     */
    @Unique
    private boolean icpm$canOnlyPerformWeakStrike(Player self) {
        // 配置项 weakStrike=false 时关闭弱击：空手/未持工具也能正常造成伤害
        if (!ICPMConfig.INSTANCE.isWeakStrikeEnabled()) {
            return false;
        }
        ItemStack held = self.getMainHandItem();
        if (!held.isEmpty() && icpm$preventsHandDamage(held)) {
            return false;
        }
        if (self.getHealth() < 2.0f) {
            return true;
        }
        // R196 hasFoodEnergy() = satiation + nutrition != 0
        if (ICPMFoodStats.INSTANCE.getSatiation(self) + ICPMFoodStats.INSTANCE.getNutrition(self) == 0) {
            return true;
        }
        return self.getAttributeValue(Attributes.ATTACK_DAMAGE) < 1.0;
    }

    /** R196 {@code Item.preventsHandDamage()}：ItemTool 系 ∪ 木棍 ∪ 骨头。 */
    @Unique
    private boolean icpm$preventsHandDamage(ItemStack stack) {
        if (stack.is(Items.STICK) || stack.is(Items.BONE)) {
            return true;
        }
        return ICPMToolProperties.INSTANCE.getToolCategory(stack) != null;
    }

    /**
     * R196 {@code EntityLivingBase.knockBack(attacker, 0.6f)} 的近似：
     * 水平方向沿「攻击者 → 受击者」、强度 0.4×0.6，竖直 +0.4×0.6（封顶 0.4），并先把既有动量减半。
     */
    @Unique
    private void icpm$applyWeakStrikeKnockback(Entity target, Player self) {
        double dx = self.getX() - target.getX();
        double dz = self.getZ() - target.getZ();
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len < 0.01) {
            dx = (self.getRandom().nextDouble() - self.getRandom().nextDouble()) * 0.01;
            dz = (self.getRandom().nextDouble() - self.getRandom().nextDouble()) * 0.01;
            len = Math.sqrt(dx * dx + dz * dz);
        }
        double strength = 0.4 * 0.6;
        Vec3 dm = target.getDeltaMovement();
        target.setDeltaMovement(
                dm.x / 2.0 - dx / len * strength,
                Math.min(dm.y / 2.0 + strength, 0.4),
                dm.z / 2.0 - dz / len * strength);
        target.hurtMarked = true;
    }
}
