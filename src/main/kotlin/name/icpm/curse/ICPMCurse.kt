package name.icpm.curse

import net.minecraft.util.RandomSource

/**
 * ICPM 女巫诅咒类型 —— R196 Curse.java 忠实移植（Forge 1.20.1）。
 *
 * 16 类：装备加速腐坏 / 无法屏息 / 无法奔跑 / 厌食动物 / 厌食植物 / 禁饮 / 末影人敌对 / 笨拙 /
 * 植物缠绕 / 无法穿戴盔甲 / 无法开启箱子 / 无法入眠 / 蜘蛛·狼·苦力怕·亡灵之惧。
 * key 对应语言键 curse.&lt;key&gt;.name / .desc。
 */
enum class ICPMCurse(val id: Int, val key: String) {
    EQUIPMENT_DECAYS_FASTER(1, "equipmentDecay"),
    CANNOT_HOLD_BREATH(2, "cantHoldBreath"),
    CANNOT_RUN(3, "cantRun"),
    CANNOT_EAT_ANIMALS(4, "cantEatAnimals"),
    CANNOT_EAT_PLANTS(5, "cantEatPlants"),
    CANNOT_DRINK(6, "cantDrink"),
    ENDERMEN_AGGRO(7, "endermenEnemy"),
    CLUMSINESS(8, "clumsiness"),
    ENTANGLEMENT(9, "entanglement"),
    CANNOT_WEAR_ARMOR(10, "cantWearArmor"),
    CANNOT_OPEN_CHESTS(11, "cantOpenChests"),
    CANNOT_SLEEP(12, "cantSleep"),
    FEAR_OF_SPIDERS(13, "fearOfSpiders"),
    FEAR_OF_WOLVES(14, "fearOfWolves"),
    FEAR_OF_CREEPERS(15, "fearOfCreepers"),
    FEAR_OF_UNDEAD(16, "fearOfUndead");

    fun titleKey(): String = "curse.$key.name"
    fun descKey(): String = "curse.$key.desc"

    companion object {
        /** R196 Curse.getRandomCurse：从全部 16 类中随机取一。 */
        fun getRandom(random: RandomSource): ICPMCurse = entries[random.nextInt(entries.size)]

        fun fromId(id: Int): ICPMCurse? = entries.firstOrNull { it.id == id }
    }
}
