package name.icpm.feature.curse;

/**
 * ICPM 女巫诅咒类型 —— R196 {@code Curse.java} 忠实移植（1.12.2）。
 *
 * R196 判决源（1.6.4-MITE decompile，Curse.java:11-26）：16 类，id 1-16。
 * key 对应语言键 {@code curse.<key>.name} / {@code curse.<key>.desc}。
 */
public enum ICPMCurse {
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

    private final int id;
    private final String key;

    ICPMCurse(int id, String key) {
        this.id = id;
        this.key = key;
    }

    public int getId() {
        return id;
    }

    public String getKey() {
        return key;
    }

    public String titleKey() {
        return "curse." + key + ".name";
    }

    public String descKey() {
        return "curse." + key + ".desc";
    }

    public static ICPMCurse fromId(int id) {
        for (ICPMCurse curse : values()) {
            if (curse.id == id) {
                return curse;
            }
        }
        return null;
    }

    /** R196 Curse.getRandomCurse：从全部 16 类中随机取一 */
    public static ICPMCurse getRandom(java.util.Random random) {
        return values()[random.nextInt(values().length)];
    }
}
