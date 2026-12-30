package name.icpm.common

import net.minecraft.world.item.ItemStack

/**
 * R196 组件难度表移植（判决源）：
 * - `RecipeHelper.addRecipe:28-62`：配方难度 = **Σ组件难度**；未设难度的组件 warning 后 continue（不计入）；
 * - `ItemIngot.getCraftingDifficultyAsComponent:19-21`：金属锭 = 材料耐久 × 100；
 * - `ItemNugget:16`：金属粒 = 锭 / 9；
 * - `BlockOreStorage.getCraftingDifficultyAsComponent:27-32`：金属块 = 锭 × 9；
 * - 高频组件锚点（Item.java 构造）：木棍/线/羽毛/黏土/纸/小麦/火药/萤石粉 25，皮革/骨头/甘蔗 100，烈焰棒 200。
 *
 * 材料耐久锚点（R196 Material.durability，金属）：copper/silver/gold 4.0、iron 8.0、
 * ancient_metal 16.0、mithril 64.0、adamantium 256.0；下界合金为 ICPM 自增体系，
 * 按 R196 金属耐久序列（4→8→16→64→256）类推 1024。
 *
 * 由此：铁砧（3 块+4 锭 ≈ 31×800）≈ 2.5 万难度 → 周期上万 tick（数分钟级），复刻
 * R196「砧类物品合成速度极其慢」；铜工具（3 锭+2 棍 = 1250）≈ 457 tick 等。
 */
object ICPMComponentDifficulty {

    /** R196 Material.durability（金属）：按物品 id 前缀判定；非金属返回 -1。 */
    private fun metalDurability(path: String): Float = when {
        path.startsWith("copper_") || path.startsWith("silver_") || path.startsWith("gold_") -> 4.0f
        path.startsWith("iron_") -> 8.0f
        path.startsWith("ancient_metal_") -> 16.0f
        path.startsWith("mithril_") -> 64.0f
        path.startsWith("adamantium_") -> 256.0f
        path.startsWith("netherite_") -> 1024.0f
        else -> -1.0f
    }

    /** 高频组件锚点（R196 Item.java 构造时的 setCraftingDifficultyAsComponent）。 */
    private val FIXED_COMPONENTS: Map<String, Float> = mapOf(
        "stick" to 25f,
        "string" to 25f,
        "feather" to 25f,
        "leather" to 100f,
        "clay_ball" to 25f,
        "paper" to 25f,
        "wheat" to 25f,
        "gunpowder" to 25f,
        "glowstone_dust" to 25f,
        "bone" to 100f,
        "blaze_rod" to 200f,
        "sugar_cane" to 100f
    )

    /** 单个组件的难度（未收录组件返回 0，不计入 —— R196 addRecipe 的 continue 语义）。 */
    fun componentDifficulty(stack: ItemStack): Float {
        if (stack.isEmpty) return 0f
        val path = stack.item.builtInRegistryHolder().key().identifier().path
        FIXED_COMPONENTS[path]?.let { return it }
        val durability = metalDurability(path)
        if (durability > 0f) {
            return when {
                path.endsWith("_ingot") -> durability * 100.0f
                path.endsWith("_nugget") -> durability * 100.0f / 9.0f
                path.endsWith("_block") -> durability * 900.0f
                else -> 0f
            }
        }
        return 0f
    }

    /** R196 RecipeHelper.addRecipe —— 配方难度 = Σ组件难度。 */
    fun sumComponentDifficulty(components: List<ItemStack>): Float {
        var sum = 0f
        for (stack in components) {
            sum += componentDifficulty(stack)
        }
        return sum
    }
}
