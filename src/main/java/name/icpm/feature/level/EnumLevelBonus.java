package name.icpm.feature.level;

/**
 * R196 玩家等级加成类型（判决源 EntityPlayer.java:58 / :672）。
 *
 * <p>R196 原枚举含 HARVESTING、MELEE_DAMAGE 等多种；本移植仅接入已证实的两类：
 * <ul>
 *   <li>{@link #HARVESTING} —— 挖掘速度加成（EntityPlayer.java:942）；</li>
 *   <li>{@link #MELEE_DAMAGE} —— 近战伤害加成（EntityPlayer.java:1169-1171）。</li>
 * </ul>
 * 其余类型（防御/弓箭等）待对应系统落地后再补。
 */
public enum EnumLevelBonus {
    HARVESTING,
    MELEE_DAMAGE
}
