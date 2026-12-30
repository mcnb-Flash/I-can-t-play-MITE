package name.icpm.feature.mob;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 {@code World.getClosestPrey}（{@code World.java:4223-4238}）与
 * {@code Entity.isTrueAnimal}（{@code Entity.java:2803-2808}）的 1.12.2 等价实现。
 *
 * <p>R196 把「这只生物吃什么」放在 {@code EntityLivingBase.preysUpon(Entity)} 里，
 * 各生物子类覆写；再由 {@code World.getClosestPrey(attacker, max_distance,
 * requires_line_of_sight, requires_path)} 统一按 AABB 检索、过滤、取最近。
 * 1.12.2 没有这两个方法，故此处以 {@link PreyPredicate} 函数接口承载同一判据。</p>
 *
 * <p><b>逐句对照（R196 :4223-4238）</b>：</p>
 * <pre>
 * targets = getEntitiesWithinAABB(EntityLivingBase.class, boundingBox.expand(max,max,max))
 * if (targets.isEmpty()) return null
 * for target:
 *   skip if isDead || health &lt;= 0 || !preysUpon(target)
 *        || requires_line_of_sight &amp;&amp; !getEntitySenses().canSee(target)
 *        || requires_path &amp;&amp; !canPathTo(...)
 *   keep nearest by getDistanceToEntity
 * </pre>
 *
 * <p><b>平台取舍</b>：R196 的 {@code canPathTo(x,y,z,(int)max_distance)} 带最大寻路距离；
 * 1.12.2 的 {@code PathNavigateGround.getPathToXYZ} 只有 3 参（无 max_distance），
 * 本端以「能否拿到非空路径」表达，距离上限由外层 AABB 的 maxDistance 保证。</p>
 */
public final class ICPMMobPrey {

    /** R196 {@code preysUpon(Entity)} 的等价判据。 */
    public interface PreyPredicate {
        boolean preysUpon(Entity target);
    }

    private ICPMMobPrey() {
    }

    /** R196 {@code Entity.isTrueAnimal()}：真正的动物，且地狱犬不算。 */
    public static boolean isTrueAnimal(Entity entity) {
        return entity instanceof EntityAnimal && !(entity instanceof name.icpm.feature.mob.beast.EntityHellhound);
    }

    /** 蝙蝠系共用的猎物判据：非创造玩家 / 真动物 / 村民（{@code EntityVampireBat.preysUpon}）。 */
    public static boolean preysUponPlayerAnimalVillager(Entity entity) {
        if (entity instanceof EntityPlayer) {
            return !((EntityPlayer) entity).isCreative();
        }
        return isTrueAnimal(entity) || entity instanceof EntityVillager;
    }

    /**
     * R196 {@code World.getClosestPrey}.
     *
     * @param requiresLineOfSight 对应 R196 的 {@code requires_line_of_sight}（走 {@code EntitySenses.canSee}）
     * @param requiresPath        对应 R196 的 {@code requires_path}（本端走 {@code getPathToXYZ}）
     */
    public static EntityLivingBase getClosestPrey(EntityLiving attacker, double maxDistance,
                                                   boolean requiresLineOfSight, boolean requiresPath,
                                                   PreyPredicate predicate) {
        World world = attacker.world;
        if (world == null) {
            return null;
        }
        List<EntityLivingBase> targets = world.getEntitiesWithinAABB(EntityLivingBase.class,
                attacker.getEntityBoundingBox().grow(maxDistance, maxDistance, maxDistance));
        if (targets.isEmpty()) {
            return null;
        }
        EntityLivingBase closest = null;
        float closestDistance = 0.0F;
        for (EntityLivingBase target : targets) {
            if (target.isDead || target.getHealth() <= 0.0F || !predicate.preysUpon(target)) {
                continue;
            }
            if (requiresLineOfSight && !attacker.getEntitySenses().canSee(target)) {
                continue;
            }
            if (requiresPath) {
                BlockPos pos = new BlockPos(target.posX, target.getEntityBoundingBox().minY, target.posZ);
                Path path = attacker.getNavigator().getPathToXYZ(pos.getX(), pos.getY(), pos.getZ());
                if (path == null) {
                    continue;
                }
            }
            float distance = attacker.getDistance(target);
            if (closest != null && !(distance < closestDistance)) {
                continue;
            }
            closest = target;
            closestDistance = distance;
        }
        return closest;
    }
}
