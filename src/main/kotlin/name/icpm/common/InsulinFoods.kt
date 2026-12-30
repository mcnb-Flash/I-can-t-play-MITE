package name.icpm.common

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack

/**
 * 食物糖含量表 —— R196 Item.setFoodValue(..., sugar_content, ...) 的 ICPM 映射（Forge 1.20.1）。
 *
 * 糖源食物按甜度赋糖值；胰岛素反应 = sugar × MITEConstant.sugar_content_to_insulin_response(4.8)。
 * 未列入 = 无糖（糖值 0）。
 */
object InsulinFoods {

    /** R196 MITEConstant.sugar_content_to_insulin_response */
    const val SUGAR_TO_INSULIN_RESPONSE = 4.8f

    private val SUGAR: Map<String, Int> = mapOf(
        "minecraft:sugar" to 2000,
        "minecraft:honey_bottle" to 1500,
        "minecraft:cookie" to 600,
        "minecraft:cake" to 2000,
        "minecraft:pumpkin_pie" to 800,
        "minecraft:apple" to 300,
        "minecraft:golden_apple" to 400,
        "minecraft:enchanted_golden_apple" to 400,
        "minecraft:melon_slice" to 250,
        "minecraft:sweet_berries" to 200,
        "minecraft:glow_berries" to 200,
        "minecraft:milk_bucket" to 600,
        // ICPM 甜食
        "icpm:chocolate" to 1500,
        "icpm:ice_cream" to 1500,
        "icpm:sorbet" to 1400,
        "icpm:cheese" to 200,
        "icpm:orange" to 350,
        "icpm:banana" to 450,
        "icpm:blueberry" to 150,
        "icpm:cereal" to 500,
        "icpm:milk_bowl" to 500,
        "icpm:porridge" to 200
    )

    /** 食物糖含量（无糖记录返回 0）。 */
    fun sugarOf(stack: ItemStack): Int {
        if (stack.isEmpty) return 0
        val key = BuiltInRegistries.ITEM.getKey(stack.item).toString()
        return SUGAR[key] ?: 0
    }

    /** R196 getInsulinResponse = (int)(sugar_content × 4.8)。 */
    fun insulinResponse(stack: ItemStack): Int = (sugarOf(stack) * SUGAR_TO_INSULIN_RESPONSE).toInt()
}
