package name.icpm.mixin;

import name.icpm.entity.LivestockState;
import name.icpm.entity.ai.ICPMSeekFoodIfHungry;
import name.icpm.entity.ai.ICPMSeekWaterIfThirsty;
import name.icpm.entity.ai.ICPMSeekOpenSpaceIfCrowded;
import name.icpm.entity.ai.ICPMSeekShelterFromRain;
import name.icpm.entity.ai.ICPMGetOutOfWater;
import name.icpm.entity.ai.ICPMFleeWhenSpooked;
import name.icpm.entity.ai.ICPMAvoidAttackerFrightGoal;
import name.icpm.entity.ai.AvoidFireGoal;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE 牲畜 AI 注册 —— 挂在 Mob 上。
 *
 * registerGoals() 声明于 Mob，而 Cow/Pig/Sheep/Chicken 都不重写它，因此不能在
 * 多目标 {@link ICPMLivestockMixin}（目标为那四个具体类）里按 method_5959 注入
 * （目标类无该方法 → 启动崩溃）。这里改挂到声明类 Mob（单目标），用 isLivestock
 * 守卫，仅对 Cow/Pig/Sheep/Chicken 真正添加六个生理/受惊 Goal。
 *
 * 雪傀儡（R196 EntitySnowman.java:49）也在此按 instanceof 分流挂避火 Goal，
 * 避免把 @Shadow goalSelector 挂到未声明该字段的 SnowGolem 上（AP 会报目标字段缺失）。
 *
 * 用官方方法名 "registerGoals" + 默认 remap=true（单目标无多目标冲突，AP 可正常
 * 解析并生成 refmap 条目）。goalSelector 是 Mob 的 protected 字段，mixin 不能
 * extends 目标自身，故用 @Shadow 暴露。
 */
@Mixin(Mob.class)
public abstract class ICPMLivestockGoalsMixin {

    @Shadow protected GoalSelector goalSelector;

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void icpm$registerGoals(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        // Mob 也涵盖 AmbientMob（蝙蝠等）与非 PathfinderMob 子类，必须先按类型守卫再强转；
        // 否则这些实体 registerGoals 时会 ClassCastException。
        if (!(self instanceof PathfinderMob mob)) {
            return;
        }
        // R196 EntitySnowman.java:49：task(2) EntityAIAvoidFire
        if (self instanceof SnowGolem) {
            this.goalSelector.addGoal(2, new AvoidFireGoal(mob, 1.0));
            return;
        }
        if (!LivestockState.isLivestock(self)) {
            return;
        }
        // R196 EntityLivestock.java:48：EntityAIAvoidPotentialPredators（1/10 检查 32 格内捕食者并寻路远离）
        this.goalSelector.addGoal(1,
            new name.icpm.entity.ai.R196ExtraGoals.AvoidPotentialPredatorsGoal(mob, 1.0f));
        // R196 EntityAnimal.java:43：task(2) EntityAIAvoidFire（1/10 检查 8 格内火源并寻路远离）
        this.goalSelector.addGoal(2, new AvoidFireGoal(mob, 1.0));
        // R196 定向逃跑：重伤且攻击者临近时，沿"远离攻击者"方向持续逃窜（含加速）。
        // 优先级 2——低于避怪(1)，高于随机惊慌(3)与生理需求目标(5-6)。
        this.goalSelector.addGoal(2, new ICPMAvoidAttackerFrightGoal(mob, 1.7));
        // R196 受惊传染驱动：被同伴惊吓、或直接被攻击（spook 已标记）的动物，
        // 在此目标下随机四散奔逃。优先级 3——低于定向逃跑(2)。
        this.goalSelector.addGoal(3, new ICPMFleeWhenSpooked(mob, 1.5));
        // 生理需求目标放到低优先级，平时动物保持安静。
        this.goalSelector.addGoal(5, new ICPMSeekFoodIfHungry(mob, 1.0, true));
        this.goalSelector.addGoal(5, new ICPMSeekWaterIfThirsty(mob, 1.0, false));
        this.goalSelector.addGoal(5, new ICPMSeekShelterFromRain(mob, 1.0, true));
        this.goalSelector.addGoal(6, new ICPMSeekOpenSpaceIfCrowded(mob, 1.0));
        this.goalSelector.addGoal(6, new ICPMGetOutOfWater(mob, 1.0));
    }
}
