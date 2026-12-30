package name.icpm.feature.watcher;

import net.minecraft.entity.Entity;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.feature.mob.elemental.EntityEarthElemental;
import name.icpm.feature.mob.undead.EntityGhoul;

/**
 * R196 {@code EntityAnimalWatcher} 三个子类的 AI 注入与逐 tick 驱动。
 *
 * <p>R196 中 {@code EntityEarthElemental.java:37}、{@code EntityGhoul.java:34}、
 * {@code EntityZombie.java:54} 均继承 {@code EntityAnimalWatcher}，后者构造器
 * （{@code EntityAnimalWatcher.java:49-52}）以优先级 1 安装 {@code EntityAIWatchAnimal}。
 * 1.12.2 不改继承链，在实体入世界时按同一优先级注入，并用 {@code LivingUpdateEvent}
 * 驱动 {@code onUpdate_} 的朝向与失格判定、{@code LivingDeathEvent} 触发 {@code cancelBlockDestruction}。</p>
 */
public final class ICPMWatcherEvents {

    private static final String TAG_AI_INSTALLED = "icpm_watcher_ai";

    public ICPMWatcherEvents() {
    }

    private static boolean isWatcher(Entity entity) {
        return entity instanceof EntityEarthElemental
                || entity instanceof EntityGhoul
                || entity instanceof EntityZombie;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        if (event.getWorld().isRemote || !(event.getEntity() instanceof EntityMob)) {
            return;
        }
        EntityMob mob = (EntityMob) event.getEntity();
        if (!isWatcher(mob) || mob.getEntityData().getBoolean(TAG_AI_INSTALLED)) {
            return;
        }
        mob.tasks.addTask(1, new ICPMAIWatchAnimal(mob));
        mob.getEntityData().setBoolean(TAG_AI_INSTALLED, true);
    }

    @SubscribeEvent
    public void onLivingUpdate(LivingEvent.LivingUpdateEvent event) {
        if (event.getEntityLiving().world.isRemote) {
            return;
        }
        if (!(event.getEntityLiving() instanceof EntityMob)) {
            return;
        }
        EntityMob mob = (EntityMob) event.getEntityLiving();
        if (isWatcher(mob)) {
            ICPMAnimalWatcher.onUpdate(mob);
        }
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntityLiving().world.isRemote) {
            return;
        }
        if (event.getEntityLiving() instanceof EntityMob && isWatcher(event.getEntityLiving())) {
            ICPMAnimalWatcher.cancelBlockDestruction((EntityMob) event.getEntityLiving());
        }
    }
}
