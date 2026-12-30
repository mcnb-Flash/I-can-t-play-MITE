package name.icpm.common

/**
 * 物品品质等级枚举（基于 ICPM R196；Forge 1.20.1 移植）。
 *
 * 品质等级影响物品的耐久度修正：
 * wretched 0.5x / poor 0.75x / average 1.0x（默认）/ fine 1.5x / excellent 2.0x /
 * superb 2.5x / masterwork 3.0x / legendary 3.5x。
 *
 * 说明：Fabric 端有自定义 `ordinal` 字段（恰与声明顺序一致）；Kotlin 枚举内置 `ordinal` 同名不可覆盖，
 * 且二者数值相同，故直接用内置 [ordinal]，`serialName` 承载 R196 序列化用小写名。
 */
enum class EnumQuality(
    /** R196 序列化用小写名（wretched/poor/…）。 */
    val serialName: String,
    /** 中文描述符（tooltip 展示）。 */
    val descriptor: String,
    /** 耐久度修正系数。 */
    val durabilityModifier: Float
) {
    WRETCHED("wretched", "粗糙", 0.5f),
    POOR("poor", "劣质", 0.75f),
    AVERAGE("average", "普通", 1.0f),
    FINE("fine", "精良", 1.5f),
    EXCELLENT("excellent", "优秀", 2.0f),
    SUPERB("superb", "卓越", 2.5f),
    MASTERWORK("masterwork", "大师", 3.0f),
    LEGENDARY("legendary", "传说", 3.5f);

    /** 品质等级（用于合成时间计算；= 声明顺序）。 */
    val qualityLevel: Int get() = ordinal

    /** 下一个品质等级；已最高则 null。 */
    fun next(): EnumQuality? = entries.firstOrNull { it.ordinal == ordinal + 1 }

    /** 上一个品质等级；已最低则 null。 */
    fun previous(): EnumQuality? = entries.firstOrNull { it.ordinal == ordinal - 1 }

    companion object {
        /** 根据序列化名获取品质；无匹配返回 [AVERAGE]。 */
        fun fromName(name: String): EnumQuality =
            entries.firstOrNull { it.serialName == name } ?: AVERAGE

        /** 根据等级获取品质；无匹配返回 [AVERAGE]。 */
        fun fromOrdinal(ordinal: Int): EnumQuality =
            entries.firstOrNull { it.ordinal == ordinal } ?: AVERAGE
    }
}
