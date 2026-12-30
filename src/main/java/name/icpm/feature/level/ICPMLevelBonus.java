package name.icpm.feature.level;

/**
 * R196 玩家等级加成计算（判决源 EntityPlayer.getLevelModifier，EntityPlayer.java:672-681）。
 *
 * <pre>
 *   public static float getLevelModifier(int level, EnumLevelBonus kind) {
 *       if (level > 0 && kind == EnumLevelBonus.MELEE_DAMAGE) {
 *           return (float)level * 0.005f;   // 近战伤害：每级 +0.5%
 *       }
 *       return (float)level * 0.02f;        // 其余（含 HARVESTING）：每级 +2%
 *   }
 * </pre>
 *
 * <p>1.12.2 移植口径：R196 的加成在技能系统（areSkillsEnabled / hasSkill）开启时，
 * 近战加成还要求持有 FIGHTING 技能（:1169）。本移植尚未实现技能系统，按「技能未启用」分支处理：
 * {@code !areSkillsEnabled()} 为真 → 近战加成照常生效（与 R196 该分支一致），作为平台取舍记录在案。
 */
public final class ICPMLevelBonus {

    private ICPMLevelBonus() {
    }

    /** 返回指定等级的加成倍率增量（即公式返回值，调用方应 {@code 1 + 返回值}）。 */
    public static float getLevelModifier(int level, EnumLevelBonus kind) {
        if (level > 0 && kind == EnumLevelBonus.MELEE_DAMAGE) {
            return (float) level * 0.005f;
        }
        return (float) level * 0.02f;
    }
}
