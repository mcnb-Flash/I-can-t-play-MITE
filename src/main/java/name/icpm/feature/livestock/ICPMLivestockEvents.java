package name.icpm.feature.livestock;

import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.feature.livestock.ai.ICPMAIAvoidPotentialPredators;
import name.icpm.feature.livestock.ai.ICPMAIFleeAttackerOrPanic;
import name.icpm.feature.livestock.ai.ICPMAIGetOutOfWater;
import name.icpm.feature.livestock.ai.ICPMAISeekFoodIfHungry;
import name.icpm.feature.livestock.ai.ICPMAISeekOpenSpaceIfCrowded;
import name.icpm.feature.livestock.ai.ICPMAISeekShelterFromRain;
import name.icpm.feature.livestock.ai.ICPMAISeekWaterIfThirsty;

/**
 * 牧场系统的事件入口：把 {@link ICPMLivestock} 挂到原版四种家畜身上。
 *
 * <p>R196 是在 {@code EntityLivestock} 的构造器里一次性装好 AI 的；1.12.2 不能改继承，
 * 所以改成"实体进入世界时补装"。装 AI 比在构造器里晚一点没关系 —— AI 表是每 tick
 * 重新遍历的，只要在第一次 {@code updateAITasks} 之前挂上就行。
 */
public final class ICPMLivestockEvents {

    private static final String TAG_AI_INSTALLED = "icpm_ai_installed";
    private static final String TAG_FLEE_AI_INSTALLED = "icpm_flee_ai_installed";

    /** R196 的优先级：找食 2、找水 2、避捕食者 2、散拥挤 3、避雨 4、出水 4。 */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote) {
            return;
        }
        if (!(event.getEntity() instanceof EntityAnimal)) {
            return;
        }
        EntityAnimal animal = (EntityAnimal) event.getEntity();
        if (ICPMLivestock.isLivestock(animal)) {
            ICPMLivestock.initIfNeeded(animal);
            installAi(animal);
        }
        // R196 把逃跑任务装在所有动物构造器里（优先级 1）：牛/羊/猪/鸡/狼/马各有自己的速度与恐慌率
        installFleeAi(animal);
    }

    private void installAi(EntityAnimal animal) {
        if (animal.getEntityData().getBoolean(TAG_AI_INSTALLED)) {
            return;
        }
        animal.tasks.addTask(2, new ICPMAISeekFoodIfHungry(animal, 1.0F, true));
        animal.tasks.addTask(2, new ICPMAISeekWaterIfThirsty(animal, 1.0F, false));
        animal.tasks.addTask(3, new ICPMAISeekOpenSpaceIfCrowded(animal, 1.0F));
        animal.tasks.addTask(2, new ICPMAIAvoidPotentialPredators(animal, 1.0F, true));
        animal.tasks.addTask(4, new ICPMAISeekShelterFromRain(animal, 1.0F, true));
        animal.tasks.addTask(4, new ICPMAIGetOutOfWater(animal, 1.0F));
        animal.getEntityData().setBoolean(TAG_AI_INSTALLED, true);
    }

    /**
     * R196 {@code EntityAIFleeAttackerOrPanic} 的构造参数（各畜种构造器实证）：
     * 鸡 {@code (1.3, 0.75)}、牛 {@code (1.6, 0.5)}、猪 {@code (1.4, 0.5)}、羊 {@code (1.4, 0.5)}、
     * 狼 {@code (1.0, 0.0)}、马 {@code (1.2, 0.25)}，第三参 swim_if_necessary 均为 true，
     * 任务优先级均为 1。
     */
    private void installFleeAi(EntityAnimal animal) {
        if (animal.getEntityData().getBoolean(TAG_FLEE_AI_INSTALLED)) {
            return;
        }
        float speed;
        float chance;
        if (animal instanceof EntityChicken) {
            speed = 1.3F;
            chance = 0.75F;
        } else if (animal instanceof EntityCow) {
            speed = 1.6F;
            chance = 0.5F;
        } else if (animal instanceof EntityPig) {
            speed = 1.4F;
            chance = 0.5F;
        } else if (animal instanceof EntitySheep) {
            speed = 1.4F;
            chance = 0.5F;
        } else if (animal instanceof EntityWolf) {
            speed = 1.0F;
            chance = 0.0F;
        } else if (animal instanceof EntityHorse) {
            speed = 1.2F;
            chance = 0.25F;
        } else {
            return;
        }
        animal.tasks.addTask(1, new ICPMAIFleeAttackerOrPanic(animal, speed, chance, true));
        animal.getEntityData().setBoolean(TAG_FLEE_AI_INSTALLED, true);
    }

    /**
     * 幼崽继承双亲体质（R196 {@code adoptWellnessFromParents}）。
     *
     * <p>走 Forge 的 {@code BabyEntitySpawnEvent}，因为它恰好出现在
     * {@code EntityAIMate.spawnBaby()} 里 {@code createChild} 之后，母体 / 父体 / 幼崽
     * 三者都能拿到，不需要动 mixin。
     */
    @SubscribeEvent
    public void onBabySpawn(net.minecraftforge.event.entity.living.BabyEntitySpawnEvent event) {
        if (!(event.getChild() instanceof EntityAnimal)) {
            return;
        }
        EntityAnimal child = (EntityAnimal) event.getChild();
        if (!ICPMLivestock.isLivestock(child)) {
            return;
        }
        ICPMLivestock.adoptWellnessFromParents(child, event.getParentA(), event.getParentB());
    }

    /**
     * 每 tick 的家畜结算，对应 R196 {@code EntityLivestock.onLivingUpdate} 的服务端分支。
     *
     * <p>这里不能偷懒只处理 {@code ticksExisted % 100 == 0} 的那一帧：粪便倒计时是每 tick 递减的，
     * 踩踏也要在每跨过一格时立刻判定。所以每 tick 都进 {@link ICPMLivestock#tick}，
     * 由它内部区分轻重。
     */
    @SubscribeEvent
    public void onLivingUpdate(net.minecraftforge.event.entity.living.LivingEvent.LivingUpdateEvent event) {
        if (event.getEntityLiving().world.isRemote) {
            return;
        }
        if (!(event.getEntityLiving() instanceof EntityAnimal)) {
            return;
        }
        EntityAnimal animal = (EntityAnimal) event.getEntityLiving();
        // 记仇倒计时 / 逃跑标记 / 受惊计时对所有动物生效（含狼、马）
        ICPMSpook.tick(animal);
        ICPMLivestock.tick(animal);
    }
}
