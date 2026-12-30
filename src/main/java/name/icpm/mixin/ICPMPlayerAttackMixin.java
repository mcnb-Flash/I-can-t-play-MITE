package name.icpm.mixin;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.FoodStats;
import name.icpm.feature.level.EnumLevelBonus;
import name.icpm.feature.level.ICPMLevelBonus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * R196 玩家等级/血量战斗机制（EntityPlayer.attackTargetEntityWithCurrentItem + canOnlyPerformWeakStrike）。
 *
 * <p>判决源（R196 反编译，唯一权威）：
 * <pre>
 *   // 近战伤害加成（EntityPlayer.java:1169-1171）
 *   if (getLevelModifier(MELEE_DAMAGE) < 0 || !areSkillsEnabled() || hasSkill(FIGHTING))
 *       damage *= 1.0f + getLevelModifier(MELEE_DAMAGE);
 *
 *   // 弱击（EntityPlayer.java:2654-2655）
 *   public boolean canOnlyPerformWeakStrike() {
 *       return !isHoldingItemThatPreventsHandDamage()
 *           && (getHealth() < 2.0f || !hasFoodEnergy() || attackDamage < 1.0);
 *   }
 * </pre>
 *
 * <p>1.12.2 移植口径：
 *  - MELEE_DAMAGE 加成：本移植无技能系统，按 R196「技能未启用」分支（{@code !areSkillsEnabled()}）处理，
 *    即加成照常生效（与 R196 该分支一致）；每级 +0.5%（getLevelModifier:672-677）。
 *  - 弱击：血量 &lt; 2 或 无食物能量（foodLevel 与 saturationLevel 皆 0）或 攻击伤害 &lt; 1 时，
 *    近战伤害被结算为 0（对应 R196 EntityLivingBase.attackEntityFromHelper:691 的提前 return，弱击不造成伤害）。
 *  - {@code isHoldingItemThatPreventsHandDamage()} 在 1.12.2 无对应概念，略去（不影响弱击触发条件主体）。
 *
 * <p>实现要点（2026-11-05 生产崩溃后重做，勿凭记忆）：
 *  - <b>不用 @Shadow</b>。Mixin 查 {@code @Shadow} 字段走 {@code MixinTargetContext.findRemappedField}，
 *    那条路是 RemapperChain（生产环境对 MCP 名做恒等映射、返回 null），<b>不读 refmap</b>；
 *    而 {@code aliases} 只允许目标成员是 private（{@code MixinPreProcessorStandard.attachFields}
 *    里判的是目标字段的 ACC_PRIVATE）。{@code foodStats}/{@code experienceLevel} 都是 public，
 *    两条路都走不通，实测报 {@code Non-private field cannot be aliased}。
 *    改为强转 {@code this} 后走公开入口：{@code getFoodStats()}（{@code func_71024_bL}）、
 *    直接读 {@code experienceLevel} 字段（public，reobf 会把引用改写成 {@code field_71068_ca}）。
 *  - {@code getHealth()/getEntityAttribute()} 继承自 EntityLivingBase 且 getHealth 为 final，
 *    同样直接强转调用。
 *  - @At 的 INVOKE 目标写 MCP 名 {@code attackEntityFrom}：由 refmap 在生产环境映射到 {@code func_70097_a}。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMPlayerAttackMixin {

    private FoodStats icpm$foodStats() {
        return ((EntityPlayer) (Object) this).getFoodStats();
    }

    private int icpm$experienceLevel() {
        return ((EntityPlayer) (Object) this).experienceLevel;
    }

    // getHealth / getEntityAttribute 继承自 EntityLivingBase 且 getHealth 为 final，
    // 故通过强转 this 为 EntityLivingBase 直接调用。
    private float icpm$getHealth() {
        return ((EntityLivingBase) (Object) this).getHealth();
    }

    private IAttributeInstance icpm$getEntityAttribute(IAttribute attribute) {
        return ((EntityLivingBase) (Object) this).getEntityAttribute(attribute);
    }

    /** R196:2654 弱击判定（1.12.2 适配：无 isHoldingItemThatPreventsHandDamage 概念）。 */
    private boolean icpm$canOnlyPerformWeakStrike() {
        if (this.icpm$getHealth() < 2.0f) {
            return true;
        }
        FoodStats stats = this.icpm$foodStats();
        if (stats.getFoodLevel() <= 0 && stats.getSaturationLevel() <= 0.0f) {
            return true;
        }
        return this.icpm$getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).getAttributeValue() < 1.0;
    }

    @ModifyArgs(method = "attackTargetEntityWithCurrentItem",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/entity/Entity;attackEntityFrom(Lnet/minecraft/util/DamageSource;F)Z"))
    private void icpm$modifyPlayerAttackDamage(Args args, Entity target) {
        float damage = args.<Float>get(1);
        if (damage <= 0.0f) {
            return;
        }
        if (this.icpm$canOnlyPerformWeakStrike()) {
            // R196:691 弱击：伤害提前结算为 0（不造成伤害）
            args.set(1, 0.0f);
            return;
        }
        // R196:1169-1171 玩家等级近战伤害加成（技能未启用分支 → 生效）
        damage *= 1.0f + ICPMLevelBonus.getLevelModifier(this.icpm$experienceLevel(), EnumLevelBonus.MELEE_DAMAGE);
        args.set(1, damage);
    }
}
