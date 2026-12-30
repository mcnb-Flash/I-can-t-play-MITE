package name.icpm.network

/**
 * 客户端营养值缓存（Forge 1.20.1）。
 *
 * 由 [NutritionSyncPacket]（S→C）在客户端填充；营养 GUI 显示层后续批次读取。
 */
object ICPMClientNutrition {
    @JvmField
    var protein = 0

    @JvmField
    var essentialFats = 0

    @JvmField
    var phytonutrients = 0

    fun set(protein: Int, essentialFats: Int, phytonutrients: Int) {
        this.protein = protein
        this.essentialFats = essentialFats
        this.phytonutrients = phytonutrients
    }
}
