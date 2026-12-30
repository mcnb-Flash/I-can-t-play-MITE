package name.icpm.mixin;

import name.icpm.common.ICPMTension;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * G3：蜘蛛药水概率吃张力（R196 EntitySpider.onSpawnWithEgg + SpiderEffectsGroupData 忠实移植）。
 *
 * <p>R196：仅困难难度（difficultySetting &gt; 2）概率 = 10% × 张力。药水四选一（速度/力量/再生/隐身），
 * 无限时长。注入 {@link Spider#finalizeSpawn} TAIL：原版 Spider 与 ICPM 全部蜘蛛变体
 * （ICPMSpiderVariant 子类）都会经由 Spider.finalizeSpawn，故一次注入全覆盖。
 *
 * <p>1.20.1 适配：MobEffects 字段为旧名（MOVEMENT_SPEED/DAMAGE_BOOST/REGENERATION/INVISIBILITY），
 * 且为 MobEffect（非 Holder），直接用于 MobEffectInstance 构造。
 */
@Mixin(Spider.class)
public class SpiderTensionPotionForgeMixin {

    @Inject(method = "finalizeSpawn", at = @At("TAIL"))
    private void icpm$tensionPotion(ServerLevelAccessor level, DifficultyInstance difficulty,
                                    MobSpawnType reason, SpawnGroupData spawnData, CompoundTag tag,
                                    CallbackInfoReturnable<SpawnGroupData> cir) {
        Spider self = (Spider) (Object) this;
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        // R196：仅困难难度
        if (sl.getDifficulty() != Difficulty.HARD) {
            return;
        }
        // R196：概率 = 10% × 张力因子
        float tension = ICPMTension.INSTANCE.getTension(sl, self.blockPosition());
        if (self.getRandom().nextFloat() >= 0.10f * tension) {
            return;
        }
        // R196 SpiderEffectsGroupData：0-3 → 速度/力量/再生/隐身（无限时长）
        MobEffect effect;
        int roll = self.getRandom().nextInt(4);
        if (roll == 0) {
            effect = MobEffects.MOVEMENT_SPEED;
        } else if (roll == 1) {
            effect = MobEffects.DAMAGE_BOOST;
        } else if (roll == 2) {
            effect = MobEffects.REGENERATION;
        } else {
            effect = MobEffects.INVISIBILITY;
        }
        self.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0));
    }
}
