package name.icpm.item

import name.icpm.ICPM
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.item.Item
import net.minecraft.world.item.Items
import net.minecraftforge.registries.ForgeRegistries

/**
 * ICPM 多级桶索引（Forge 1.20.1 移植）。
 *
 * 与 Fabric 的差异：Fabric 用急切注册 + 静态 Map；Forge 的 DeferredRegister 是惰性的，
 * 注册时物品实例尚未创建，故改为查询时经 [ForgeRegistries.ITEMS] 按 id 解析（icpm:<metal>_<type>_bucket）。
 * 铁桶族由原版 minecraft:bucket / water_bucket / lava_bucket 代表（R196 铁桶行为一致）。
 */
object ICPMBuckets {

    /** ICPM 自定义金属桶（铁走原版，不在此列）。 */
    private val METALS = listOf("copper", "silver", "gold", "ancient_metal", "mithril", "adamantium", "netherite")

    private fun item(id: String): Item? =
        ForgeRegistries.ITEMS.getValue(ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, id))

    fun emptyOf(metal: String): Item? =
        if (metal == "iron") Items.BUCKET else item("${metal}_bucket")

    fun waterOf(metal: String): Item? =
        if (metal == "iron") Items.WATER_BUCKET else item("${metal}_water_bucket")

    fun lavaOf(metal: String): Item? =
        if (metal == "iron") Items.LAVA_BUCKET else item("${metal}_lava_bucket")

    fun stoneOf(metal: String): Item? = item("${metal}_stone_bucket")

    /**
     * R196 忠实移植：岩浆桶遇水冷却 → 石桶。
     * 原版铁岩浆桶（Items.LAVA_BUCKET）→ 铁石桶；否则按金属反查对应石桶。
     */
    fun stoneBucketFromLavaBucket(lavaBucket: Item?): Item? {
        if (lavaBucket == null) return null
        if (lavaBucket == Items.LAVA_BUCKET) return item("iron_stone_bucket")
        for (metal in METALS) {
            if (lavaOf(metal) == lavaBucket) return stoneOf(metal)
        }
        return null
    }
}
