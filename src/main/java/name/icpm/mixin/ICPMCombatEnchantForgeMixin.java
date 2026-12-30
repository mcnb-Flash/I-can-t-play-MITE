package name.icpm.mixin;

import name.icpm.common.ICPMEnchantEffects;
import name.icpm.common.ICPMExperience;
import name.icpm.common.ICPMHealProgressManager;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 近战附魔（R196 EntityPlayer.attackEntityAsMob 移植）：
 * 击晕（战锤/棍棒）、吸血（剑/镰刀）、缴械（剑）注入 LivingEntity.actuallyHurt 的 HEAD；
 * 等级近战伤害加成（经验等级 → 伤害修正）注入 actuallyHurt 的 TAIL。
 *
 * <p>仅当伤害直接来源是玩家时生效，避免影响环境伤害 / 生物互殴。
 * 穿刺（镐/战斧，穿透护甲）由护甲结算内部处理，本 mixin 不涉及。
 */
@Mixin(LivingEntity.class)
public abstract class ICPMCombatEnchantForgeMixin {

    /** 近战命中结算时：击晕 / 吸血 / 缴械 */
    @Inject(method = "actuallyHurt", at = @At("HEAD"), require = 1)
    private void icpm$meleeEffects(DamageSource damageSource, float f, CallbackInfo ci) {
        LivingEntity target = (LivingEntity) (Object) this;
        if (target.level().isClientSide()) {
            return;
        }
        Entity direct = damageSource.getDirectEntity();
        if (!(direct instanceof Player player)) {
            return;
        }
        ItemStack weapon = player.getMainHandItem();

        // 击晕：概率 level/10，给目标缓慢 level*5 级，持续 level*50 tick（R196）
        int stun = ICPMEnchantEffects.INSTANCE.level(player.level(), weapon, "stun");
        if (stun > 0 && target.level().random.nextFloat() < stun / 10.0f) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, stun * 50, stun * 5));
        }

        // 吸血：概率 level/10，治疗 伤害*0.5*random（≥1）（R196 getVampiricTransfer）
        int vamp = ICPMEnchantEffects.INSTANCE.level(player.level(), weapon, "vampiric");
        if (vamp > 0 && f > 0.0f && target.isAlive() && target.level().random.nextFloat() < vamp / 10.0f) {
            int transfer = (int) (f * 0.5f * target.level().random.nextFloat());
            if (transfer < 1) {
                transfer = 1;
            }
            ICPMHealProgressManager.healAuthorized(player, transfer);
        }

        // 缴械：概率 level/10，打落目标手持武器（R196 EntityPlayer.disarming）
        int disarm = ICPMEnchantEffects.INSTANCE.level(player.level(), weapon, "disarming");
        if (disarm > 0 && target.level().random.nextFloat() < disarm / 10.0f) {
            ItemStack held = target.getMainHandItem();
            if (!held.isEmpty()) {
                target.spawnAtLocation(held.copy());
                target.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
        }
    }

    /**
     * R196 近战等级伤害加成：在最终伤害结算后，按经验等级乘 (1 + getLevelModifier(level, MELEE_DAMAGE))。
     * 仅当修正值非零（level != 0）时才改写血量，避免无效计算。
     */
    @Inject(method = "actuallyHurt", at = @At("TAIL"), require = 1)
    private void icpm$levelMeleeDamage(DamageSource damageSource, float f, CallbackInfo ci) {
        LivingEntity target = (LivingEntity) (Object) this;
        if (target.level().isClientSide()) {
            return;
        }
        Entity direct = damageSource.getDirectEntity();
        if (!(direct instanceof Player player)) {
            return;
        }
        int level = ICPMExperience.getExperienceLevel(ICPMExperience.getExperience(player));
        if (level == 0) {
            return;
        }
        float modifier = ICPMExperience.getLevelModifier(level, ICPMExperience.LevelBonus.MELEE_DAMAGE);
        float cur = target.getHealth();
        // R196: 伤害 *= 1+getLevelModifier。作用在"本次伤害额 f"上，负等级降低伤害（不治疗）。
        float after = cur - f * modifier;
        if (after < 0.0f) {
            after = 0.0f;
        }
        target.setHealth(after);
    }
}
