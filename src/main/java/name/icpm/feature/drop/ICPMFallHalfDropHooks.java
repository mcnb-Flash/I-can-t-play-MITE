package name.icpm.feature.drop;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.util.DamageSource;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * ICPM 摔落半掉落（R196：动物因摔落受到 ≥ 半数生命的伤害致死时，90% 概率不产生任何掉落）。
 *
 * 对应 1.20.1 端 {@code FallHalfDropForgeMixin}（用 mixin @Unique 字段在 hurt/dropFromLootTable 间传状态）。
 *
 * <p><b>1.12.2 差异</b>：
 * <ul>
 *   <li>ASM 无法给目标类加字段 → 改用静态 Map（键 = 实体 UUID）在本 tick 的两次注入间传状态；</li>
 *   <li>1.12.2 的死亡掉落入口是 {@code dropFewItems(boolean, int)}（1.20.1 是 3 参 dropFromLootTable）；</li>
 *   <li>动物类别判定用 {@code EnumCreatureAttribute.UNDEFINED}（1.12.2 对应 1.20.1 的 MobCategory.CREATURE）。</li>
 * </ul>
 */
public final class ICPMFallHalfDropHooks {

    /** 本 tick 置位、掉落判据后即清除 */
    private static final Map<UUID, Boolean> FALL_HALF_KILL = new HashMap<>();

    /** R196：90% 概率不产生掉落 */
    private static final float NO_DROP_CHANCE = 0.9F;

    private ICPMFallHalfDropHooks() {
    }

    /**
     * 钩子（HEAD，注入 EntityLivingBase.attackEntityFrom(DamageSource, float)）：
     * 动物 + FALL 伤害 ≥ 半血 → 置位标记。
     */
    public static void markFallHalf(EntityLivingBase self, DamageSource source, float amount) {
        if (self == null || source == null || source != DamageSource.FALL) {
            return;
        }
        // 仅动物（R196：MobCategory.CREATURE）。
        // 注意：1.12.2 的 EnumCreatureAttribute 只有 UNDEFINED/UNDEAD/ARTHROPOD/ILLAGER，
        // **没有 CREATURE 常量**（动物与普通怪物都是 UNDEFINED），故不能用该枚举判定，
        // 否则会把怪物与玩家一起算进来。改用 EntityAnimal 精确判定动物。
        if (!(self instanceof EntityAnimal)) {
            return;
        }
        if (amount >= self.getMaxHealth() / 2.0F) {
            FALL_HALF_KILL.put(self.getUniqueID(), Boolean.TRUE);
        }
    }

    /** 供自检：当前实体是否已被标记为「摔落致死半血」 */
    public static boolean isFallHalfMarked(EntityLivingBase self) {
        return self != null && FALL_HALF_KILL.containsKey(self.getUniqueID());
    }

    /**
     * 钩子（HEAD_CANCEL_IF，注入 EntityLivingBase.dropFewItems(boolean, int)）：
     * true = 取消本次掉落（跳过原方法体）。
     */
    public static boolean gateFallHalfDrop(EntityLivingBase self, boolean recentlyHit, int looting) {
        if (self == null || !FALL_HALF_KILL.remove(self.getUniqueID())) {
            return false;
        }
        // R196：摔落致死时 90% 概率完全无掉落
        return self.getRNG().nextFloat() < NO_DROP_CHANCE;
    }
}
