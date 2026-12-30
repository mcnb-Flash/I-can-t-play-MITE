package name.icpm.mixin;

import name.icpm.entity.LivestockState;
import name.icpm.entity.ai.ICPMSeekFoodIfHungry;
import name.icpm.entity.ai.ICPMSeekWaterIfThirsty;
import name.icpm.entity.ai.ICPMSeekOpenSpaceIfCrowded;
import name.icpm.entity.ai.ICPMSeekShelterFromRain;
import name.icpm.entity.ai.ICPMGetOutOfWater;
import name.icpm.entity.ai.ICPMFleeWhenSpooked;
import name.icpm.entity.ai.ICPMAvoidAttackerFrightGoal;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE 牲畜 AI 注册 —— 挂在 Mob 上（Forge 1.20.1 移植，逻辑同 Fabric）。
 * registerGoals() 声明于 Mob，Cow/Pig/Sheep/Chicken 不重写它，故挂声明类并用 isLivestock 守卫。
 */
@Mixin(Mob.class)
public abstract class ICPMLivestockGoalsForgeMixin {

    @Shadow protected GoalSelector goalSelector;

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void icpm$registerGoals(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!LivestockState.Companion.isLivestock(self)) {
            return;
        }
        PathfinderMob mob = (PathfinderMob) (Object) this;
        // 躲避捕食者（仅对怪物生效，与"受攻击"无关）：高优先级，遇怪即逃
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(
            mob, LivingEntity.class, 8.0F, 1.0, 1.2, entity -> entity instanceof Monster));
        // R196 定向逃跑：重伤且攻击者临近时，沿"远离攻击者"方向持续逃窜（含加速）。
        this.goalSelector.addGoal(2, new ICPMAvoidAttackerFrightGoal(mob, 1.7));
        // R196 受惊传染驱动：被同伴惊吓、或直接被攻击（spook 已标记）的动物，随机四散奔逃。
        this.goalSelector.addGoal(3, new ICPMFleeWhenSpooked(mob, 1.5));
        // 生理需求目标放到低优先级，平时动物保持安静。
        this.goalSelector.addGoal(5, new ICPMSeekFoodIfHungry(mob, 1.0, true));
        this.goalSelector.addGoal(5, new ICPMSeekWaterIfThirsty(mob, 1.0, false));
        this.goalSelector.addGoal(5, new ICPMSeekShelterFromRain(mob, 1.0, true));
        this.goalSelector.addGoal(6, new ICPMSeekOpenSpaceIfCrowded(mob, 1.0));
        this.goalSelector.addGoal(6, new ICPMGetOutOfWater(mob, 1.0));
    }
}
