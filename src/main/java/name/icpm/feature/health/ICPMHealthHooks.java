package name.icpm.feature.health;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * R196 最大生命值机制（忠实移植）。
 *
 * <p>判决源：
 * <ul>
 *   <li>{@code EntityLivingBase.getMaxHealth()} 内对 {@code EntityPlayer} 返回
 *       {@code ((EntityPlayer)this).getHealthLimit()}（EntityLivingBase.java:1251）——
 *       即玩家最大生命随经验等级缩放；</li>
 *   <li>{@code EntityPlayer.getHealthLimit(int level) = clamp(6 + level/5*2, 6, 20)}
 *       （EntityPlayer.java:664-666）；</li>
 *   <li>升级时若上限提高，补满差值（EntityPlayer.java:1778：
 *       {@code setHealth(getHealth() + limit - limit_before)}）。</li>
 * </ul>
 *
 * <p>1.12.2 适配：原版 {@code EntityLivingBase.getMaxHealth()} 为 {@code final}，无法子类覆盖，
 * 故用 ASM retModify 钩（仅对 {@code EntityPlayer} 生效，其余实体保持原版 maxHealth 属性）。
 * 升级补满挂在 {@code EntityPlayer.addExperience(int)} 的 HEAD/RETURN 双钩，用 ThreadLocal 传升级前上限
 * （镜像 R196 addExperience 的 {@code level_change > 0} 分支）。
 */
public final class ICPMHealthHooks {

    private ICPMHealthHooks() {
    }

    /** R196 getHealthLimit：6 + level/5*2，下限 6、上限 20（EntityPlayer.java:664-666）。 */
    public static int getHealthLimit(int level) {
        return Math.max(Math.min(6 + (level / 5) * 2, 20), 6);
    }

    /** retModify 钩：{@code EntityLivingBase.getMaxHealth()F}。 */
    public static float onGetMaxHealth(EntityLivingBase self, float original) {
        if (self instanceof EntityPlayer) {
            return (float) getHealthLimit(((EntityPlayer) self).experienceLevel);
        }
        return original;
    }

    /** 升级前上限（HEAD 钩写入，RETURN 钩读取）。 */
    private static final ThreadLocal<Float> LIMIT_BEFORE = new ThreadLocal<>();

    /** HEAD 钩：{@code EntityPlayer.addExperience(int)}。记录升级前上限。 */
    public static void onAddExperienceHead(EntityPlayer player, int amount) {
        LIMIT_BEFORE.set((float) getHealthLimit(player.experienceLevel));
    }

    /** RETURN 钩：{@code EntityPlayer.addExperience(int)}。若上限提高补满差值，降低则钳制。 */
    public static void onAddExperienceReturn(EntityPlayer player, int amount) {
        Float before = LIMIT_BEFORE.get();
        LIMIT_BEFORE.remove();
        if (before == null) {
            return;
        }
        float after = (float) getHealthLimit(player.experienceLevel);
        if (after > before) {
            // R196：getHealth() + (limit - limit_before)（EntityPlayer.java:1778）
            player.setHealth(player.getHealth() + (after - before));
        } else if (player.getHealth() > after) {
            // R196：等级下降时钳制到新上限（EntityPlayer.java:1765 setHealth(getHealth())）
            player.setHealth(after);
        }
    }
}
