package name.icpm.feature.drop;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;

import java.lang.reflect.Field;
import java.util.List;

/**
 * ICPM 玩家死亡掉落物寿命延长（R196：玩家死亡瞬间洒出的掉落物存活 15 分钟，平时丢弃仍是 5 分钟）。
 *
 * 对应 1.20.1 端 {@code PlayerDeathDropsR196ForgeMixin}（TAIL 把刚生成的掉落物 age 下调 12000）。
 *
 * <p><b>1.12.2 差异</b>：
 * <ul>
 *   <li>掉落物在 {@code EntityLivingBase.onDeath(DamageSource)} 里生成（dropFewItems/dropEquipment 均由此调用），
 *       故注入 {@code onDeath} 的返回处（等价于 1.20.1 的 dropAllDeathLoot TAIL）；</li>
 *   <li>{@code EntityItem.age} 是 private → 反射写入（Java 8 下 setAccessible 可用）。</li>
 * </ul>
 */
public final class ICPMPlayerDeathDropHooks {

    /** 刚生成判定：age 0~60 tick（死亡掉落生成瞬间） */
    private static final int FRESH_AGE = 60;

    /** age 下调量：1.12.2 的 despawn 阈值是 6000 → 存活 ≈ 18000 tick = 15 分钟 */
    private static final int AGE_EXTEND = 12000;

    private static Field ageField;
    private static boolean reflectReady;

    private ICPMPlayerDeathDropHooks() {
    }

    /**
     * 钩子（RETURN，注入 EntityLivingBase.onDeath(DamageSource) 的返回处 = TAIL）。
     */
    public static void onDeathReturn(EntityLivingBase self, DamageSource source) {
        if (self == null || self.world == null || self.world.isRemote) {
            return;
        }
        if (!(self instanceof EntityPlayer)) {
            return; // 只作用于玩家死亡掉落
        }
        AxisAlignedBB box = self.getEntityBoundingBox().grow(3.0D, 2.0D, 3.0D);
        List<EntityItem> items = self.world.getEntitiesWithinAABB(EntityItem.class, box);
        for (EntityItem item : items) {
            int age = getAge(item);
            if (age >= 0 && age < FRESH_AGE) {
                setAge(item, age - AGE_EXTEND);
            }
        }
    }

    private static int getAge(EntityItem item) {
        try {
            prepare();
            return ageField.getInt(item);
        } catch (Exception e) {
            return 0;
        }
    }

    private static void setAge(EntityItem item, int age) {
        try {
            prepare();
            ageField.setInt(item, age);
        } catch (Exception e) {
            // 反射失败时静默（不影响主流程）
        }
    }

    private static void prepare() throws NoSuchFieldException {
        if (!reflectReady) {
            ageField = EntityItem.class.getDeclaredField("age");
            ageField.setAccessible(true);
            reflectReady = true;
        }
    }
}
