package name.icpm.feature.mob;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.ai.EntityAICreeperSwell;
import net.minecraft.entity.ai.EntityAITasks;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import name.icpm.feature.mob.beast.EntityDireWolf;
import name.icpm.feature.mob.beast.EntityHellhound;
import name.icpm.feature.mob.bat.EntityGiantVampireBat;
import name.icpm.feature.mob.bat.EntityVampireBat;
import name.icpm.feature.mob.ai.ICPMAIMoveToTree;
import name.icpm.feature.mob.creeper.ICPMAICreeperSwell;

/**
 * 生物相关事件的统一接线口。两处都有 R196 源码依据：
 *
 * <ol>
 *   <li><b>替换爬行者膨胀 AI</b>：R196 改过原版 {@code EntityAICreeperSwell}
 *       （{@code :26-79}），对所有爬行者生效，不只是地狱爬行者。1.12.2 原版写死 9.0/49.0，
 *       故在实体进世界时把该 AI 换成 {@link ICPMAICreeperSwell}。</li>
 *   <li><b>打火石点狼</b>：R196 {@code ItemFlintAndSteel.java:60-80} 里右击实体时，
 *       普通狼可点燃；地狱犬只转为敌对不点燃；恐狼已驯服才可点燃、且总是转为敌对。
 *       1.12.2 的打火石只处理方块，故用 {@code EntityInteract} 事件表达。</li>
 *   <li><b>僵尸纵火 AI</b>：R196 {@code EntityZombie.java:80} 挂
 *       {@code tasks.addTask(3, new EntityAIMoveToTree(this, 1.0f))}，
 *       这是 {@code increased_chance_of_spreading_fire_countdown} 唯一的赋值入口
 *       （{@code EntityAIMoveToTree.java:55}），不接上燃烧生物就永远只有 0.00125 的蔓延率。</li>
 * </ol>
 */
public final class ICPMMobEvents {

    /**
     * R196 {@code EntityPlayerMP.java:860-865}：服务端每 tick 把 vision_dimming 的非零增量
     * 发给该玩家并发完清零。客户端侧的衰减/上报挂在 {@code ClientTickEvent}
     * （{@code ICPMVisionDimHud}），因为 {@code PlayerTickEvent} 在多人客户端会为每个
     * 可见玩家各触发一次，用它会把衰减速率放大 N 倍。
     */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && !event.player.world.isRemote) {
            ICPMVisionDimming.tick(event.player);
        }
    }

    @SubscribeEvent
    public void onEntityJoinWorld(EntityJoinWorldEvent event) {
        Entity entity = event.getEntity();
        if (entity.world.isRemote) {
            return;
        }
        // R196 EntityPlayerMP.java:319-320：登录时把持久化的客户端值注入服务端字段，
        // 下一 tick 由 onPlayerTick 发回客户端（视觉状态跨会话延续）。
        // 平台差异：1.12.2 的 EntityJoinWorldEvent 换维度也会触发，会多注入一次旧值；
        // R196 只在 readEntityFromNBT 注入。按载体差异记录，未跳过行为。
        if (entity instanceof EntityPlayer) {
            ICPMVisionDimming.restoreFromClientReport((EntityPlayer) entity);
        }
        // R196 SpawnerAnimals.java:108-110：地下世界生成吸血蝙蝠时 1/6 替换为巨蝠。
        // 1.12.2 的蝙蝠走 AMBIENT 调度（不经过 ICPMSpawnerAnimals 的替换钩子），
        // 故在实体进世界这一刻取消原实体并生成同位置的巨蝠，语义与「替换生成类」等价。
        if (entity instanceof EntityVampireBat && !(entity instanceof EntityGiantVampireBat)
                && entity.world.provider.getDimension()
                        == name.icpm.feature.underworld.ICPMUnderworldDimension.DIMENSION_ID
                && entity.world.rand.nextInt(6) == 0) {
            event.setCanceled(true);
            EntityGiantVampireBat giant = new EntityGiantVampireBat(entity.world);
            giant.setLocationAndAngles(entity.posX, entity.posY, entity.posZ,
                    entity.rotationYaw, entity.rotationPitch);
            entity.world.spawnEntity(giant);
            return;
        }
        // R196 EntityZombie.java:80：tasks.addTask(3, new EntityAIMoveToTree(this, 1.0f))。
        // 这是 increased_chance_of_spreading_fire_countdown 的唯一赋值入口，
        // 不接上「燃烧僵尸往玩家附近的树走」就永远只有 0.00125 的蔓延率。
        if (entity instanceof EntityZombie) {
            EntityZombie zombie = (EntityZombie) entity;
            for (EntityAITasks.EntityAITaskEntry entry : zombie.tasks.taskEntries) {
                if (entry.action instanceof ICPMAIMoveToTree) {
                    return;   // 换维度会再次触发同一个事件，别重复挂
                }
            }
            zombie.tasks.addTask(3, new ICPMAIMoveToTree(zombie, 1.0F));
            return;
        }
        if (!(entity instanceof EntityCreeper)) {
            return;
        }
        EntityCreeper creeper = (EntityCreeper) entity;
        EntityAITasks tasks = creeper.tasks;
        List<EntityAIBase> toRemove = new ArrayList<EntityAIBase>();
        boolean alreadySwapped = false;
        int priority = 2;   // 原版 EntityCreeper.initEntityAI 里 swell 的优先级
        for (EntityAITasks.EntityAITaskEntry entry : tasks.taskEntries) {
            if (entry.action instanceof ICPMAICreeperSwell) {
                alreadySwapped = true;
            } else if (entry.action instanceof EntityAICreeperSwell) {
                toRemove.add(entry.action);
                priority = entry.priority;
            }
        }
        if (alreadySwapped) {
            return;
        }
        for (EntityAIBase ai : toRemove) {
            tasks.removeTask(ai);
        }
        tasks.addTask(priority, new ICPMAICreeperSwell(creeper));
    }

    /** R196 {@code ItemFlintAndSteel.java:60-80}。 */
    @SubscribeEvent
    public void onFlintAndSteelOnWolf(PlayerInteractEvent.EntityInteract event) {
        if (event.getWorld().isRemote) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (held.isEmpty() || held.getItem() != Items.FLINT_AND_STEEL) {
            return;
        }
        Entity target = event.getTarget();
        EntityPlayer player = event.getEntityPlayer();
        if (!(target instanceof EntityWolf)) {
            return;
        }
        if (target instanceof EntityHellhound) {
            // R196 :64-66：地狱犬不可点燃，只设为敌对目标
            ((EntityHellhound) target).setHostileTarget(player);
            return;
        }
        if (target instanceof EntityDireWolf) {
            EntityDireWolf dire = (EntityDireWolf) target;
            if (dire.isTamed()) {
                target.setFire(6);
            }
            dire.setHostileTarget(player);
            return;
        }
        // R196 :76-78：其余狼一律可点燃
        target.setFire(6);
    }
}
