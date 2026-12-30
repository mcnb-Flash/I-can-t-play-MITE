package name.icpm.feature.combat;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;

/**
 * R196 {@code EntityLiving.increased_chance_of_spreading_fire_countdown}
 * （{@code EntityLiving.java:112} 字段、{@code :261-262} 每 tick 递减）。
 *
 * <p>作用：燃烧的 {@code EntityLiving} 把周围点着的概率从 {@code 0.00125f} 抬到
 * {@code 0.01f}（{@code Entity.java:518}），持续到计数归零。唯一把它设成 100 的地方是
 * {@code EntityAIMoveToTree.java:55}（僵尸纵火 AI 找到「靠近玩家的树」时）。
 *
 * <p><b>为什么用弱引用表而不是 NBT</b>：R196 这个字段是普通 Java 字段，不写进实体 NBT，
 * 区块卸载/重进世界后归零。1.12.2 的 {@code entity.getEntityData()} 会随实体存盘，
 * 用它会让倒计时跨卸载保留，与源码不符。弱键表在实体对象被回收时自动清除，语义一致。
 */
public final class ICPMFireSpreadCountdown {

    private static final Map<EntityLiving, Integer> VALUES =
            Collections.synchronizedMap(new WeakHashMap<EntityLiving, Integer>());

    private ICPMFireSpreadCountdown() {
    }

    /** R196 只对 {@code EntityLiving} 生效（玩家是 {@code EntityLivingBase}，不在此列）。 */
    public static int get(Entity entity) {
        if (!(entity instanceof EntityLiving)) {
            return 0;
        }
        Integer value = VALUES.get(entity);
        return value == null ? 0 : value.intValue();
    }

    public static void set(EntityLiving entity, int value) {
        VALUES.put(entity, Integer.valueOf(value));
    }

    /** {@code EntityLiving.java:261-262}：服务端每 tick 递减到 0 为止。 */
    public static void decrement(Entity entity) {
        if (!(entity instanceof EntityLiving)) {
            return;
        }
        int value = get(entity);
        if (value > 0) {
            VALUES.put((EntityLiving) entity, Integer.valueOf(value - 1));
        }
    }
}
