package name.icpm.component

/**
 * ICPM 营养值（蛋白质 / 必需脂肪 / 植物营养素；Forge 1.20.1 移植）。
 *
 * R196 营养系统的值载体。1.20.1 无 Mojang DataComponents/Codec 体系，故仅保留纯数据 +
 * with* 派生（序列化由调用方经 NBT / persistentData 处理，不走 DataComponentType）。
 */
data class NutritionComponent(
    val protein: Int,
    val essentialFats: Int,
    val phytonutrients: Int
) {
    fun withProtein(protein: Int): NutritionComponent = NutritionComponent(clamp(protein), essentialFats, phytonutrients)

    fun withEssentialFats(essentialFats: Int): NutritionComponent = NutritionComponent(protein, clamp(essentialFats), phytonutrients)

    fun withPhytonutrients(phytonutrients: Int): NutritionComponent = NutritionComponent(protein, essentialFats, clamp(phytonutrients))

    /** 营养不良：protein==0 或 phytonutrients==0（R196） */
    fun isMalnourished(): Boolean = protein == 0 || phytonutrients == 0

    /** 双重营养不良：protein==0 且 phytonutrients==0 */
    fun isDoubleMalnourished(): Boolean = protein == 0 && phytonutrients == 0

    companion object {
        const val MAX = 160000

        @JvmField
        val DEFAULT = NutritionComponent(MAX, MAX, MAX)

        private fun clamp(value: Int): Int = value.coerceIn(0, MAX)
    }
}
