package name.icpm.common

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items

/**
 * ICPM 食物数值定义（Forge 1.20.1）。
 *
 * 只提供 FoodProperties（1.20.1 进食完全由 FoodProperties 驱动：有 FOOD 即可食用，
 * 效果用 Builder.effect，容器返还用 Builder.usingConvertsTo）。原版食物数值替换由
 * ICPMVainillaFoodPatcher 在模组初始化时完成（后续批次）。
 */
object ICPMFoodProperties {

    // ==================== 构建辅助 ====================

    fun food(nutrition: Int, satMod: Float): FoodProperties = food(nutrition, satMod, false)

    fun food(nutrition: Int, satMod: Float, alwaysEdible: Boolean): FoodProperties {
        val builder = FoodProperties.Builder().nutrition(nutrition).saturationMod(satMod)
        if (alwaysEdible) builder.alwaysEat()
        return builder.build()
    }

    /**
     * 碗装食物：1.20.1 的 FoodProperties 无 usingConvertsTo（1.20.2+ 才有），
     * 吃完返还空碗由物品注册时的 `.craftRemainder(Items.BOWL)` 处理。
     */
    fun bowlFood(nutrition: Int, satMod: Float): FoodProperties =
        FoodProperties.Builder()
            .nutrition(nutrition)
            .saturationMod(satMod)
            .build()

    /**
     * R196 可食用、但 1.20.1 原版无 FoodProperties 的物品（需经 R196ConsumableItemsForgeMixin 注入）。
     *
     * key 为 1.20.1 真实注册名（注意为复数 pumpkin_seeds / melon_seeds，非 1.6.4 的 pumpkinSeeds
     * 直译）；value = (satiation, nutrition)，出处 R196 `Item.java` / `ItemEgg.java`：
     *  - :162 seeds          ItemSeeds(39, 1, 0, ...)
     *  - :216 sugar          ItemFood(97, Material.sugar, 1, 0, 1000, ...)
     *  - :224 pumpkinSeeds   ItemSeeds(105, 1, 2, ...)
     *  - :225 melonSeeds     ItemSeeds(106, 1, 1, ...)
     *  - :235 netherStalkSeeds ItemSeeds(116, 1, 1, ...)
     *  - ItemEgg.java:17     ItemEgg(88) → super(..., 1, 3, ...)
     */
    val DEFAULT_CONSUMABLE_VALUES: Map<String, Pair<Int, Int>> = mapOf(
        "wheat_seeds" to (1 to 0),
        "pumpkin_seeds" to (1 to 2),
        "melon_seeds" to (1 to 1),
        "nether_wart" to (1 to 1),
        "sugar" to (1 to 0),
        "egg" to (1 to 3)
    )

    val DEFAULT_CONSUMABLE_ITEMS: Set<String> = DEFAULT_CONSUMABLE_VALUES.keys

    /** 可种植的种子（右键耕地优先走种植而非进食，对齐 R196 ItemSeeds.hasIngestionPriority=false）。 */
    val PLANTABLE_SEED_ITEMS: Set<String> = setOf("wheat_seeds", "pumpkin_seeds", "melon_seeds")

    /**
     * 供 mixin 返回给 Item.getFoodProperties() / isEdible() 的 1.20.1 FoodProperties。
     * 数值只用于让原版进食流程启动；R196 双槽数值由 ICPMFoodStats.FOOD_VALUES 接管，
     * 故 nutrition/saturationMod 不参与 R196 结算。
     */
    @JvmStatic
    fun isDefaultConsumable(path: String): Boolean = path in DEFAULT_CONSUMABLE_ITEMS

    @JvmStatic
    fun consumableFoodProperties(path: String): FoodProperties {
        val (sat, nut) = DEFAULT_CONSUMABLE_VALUES[path] ?: return food(0, 0f)
        return food(nut, sat * 0.3f)
    }

    // ==================== 原版食物 → ICPM 数值（mixin 注入用） ====================

    val VANILLA_FOODS: Map<String, FoodProperties> = mapOf(
        "apple" to food(1, 0.3f),
        "golden_apple" to food(1, 0.3f),
        "enchanted_golden_apple" to food(1, 0.3f, true),
        "bread" to food(2, 0.6f),
        "cookie" to food(1, 0.3f),
        "melon_slice" to food(1, 0.3f),
        "pumpkin_pie" to food(6, 0.8f),
        "carrot" to food(2, 0.3f),
        "golden_carrot" to food(2, 0.3f),
        "potato" to food(1, 0.3f),
        "baked_potato" to food(2, 0.6f),
        "poisonous_potato" to food(0, 0.2f),
        "beetroot" to food(1, 0.3f),
        "beef" to food(5, 0.5f),
        "cooked_beef" to food(10, 0.8f),
        "porkchop" to food(4, 0.5f),
        "cooked_porkchop" to food(8, 0.6f),
        "chicken" to food(3, 0.5f),
        "cooked_chicken" to food(6, 0.6f),
        "mutton" to food(3, 0.5f),
        "cooked_mutton" to food(6, 0.6f),
        "rabbit" to food(2, 0.5f),
        "cooked_rabbit" to food(4, 0.6f),
        "cod" to food(2, 0.3f),
        "cooked_cod" to food(5, 0.5f),
        "salmon" to food(3, 0.3f),
        "cooked_salmon" to food(6, 0.6f),
        "tropical_fish" to food(1, 0.3f),
        "pufferfish" to food(1, 0.2f),
        "rotten_flesh" to food(2, 0.2f),
        "spider_eye" to food(1, 0.2f),
        "dried_kelp" to food(0, 0.5f),
        "sweet_berries" to food(1, 0.3f),
        "glow_berries" to food(0, 0.3f),
        "honey_bottle" to food(3, 0.5f),
        "chorus_fruit" to food(2, 0.3f),
        "wheat_seeds" to food(1, 0.5f),
        "egg" to food(1, 1.5f),
        "pumpkin_seed" to food(1, 1.0f),
        "melon_seed" to food(1, 0.5f),
        "nether_wart" to food(1, 0.5f),
        "sugar" to food(1, 0.0f)
    )

    /** 原版食物需要的 ICPM 进食效果（中毒等）。value = (效果实例, 触发概率) */
    val VANILLA_FOOD_EFFECTS: Map<String, List<Pair<MobEffectInstance, Float>>> = mapOf(
        "chicken" to listOf(MobEffectInstance(MobEffects.POISON, 400, 0) to 0.3f),
        "poisonous_potato" to listOf(MobEffectInstance(MobEffects.POISON, 100, 0) to 0.6f),
        "pufferfish" to listOf(
            MobEffectInstance(MobEffects.POISON, 1200, 1) to 1.0f,
            MobEffectInstance(MobEffects.HUNGER, 300, 2) to 1.0f,
            MobEffectInstance(MobEffects.CONFUSION, 1200, 0) to 1.0f
        ),
        "rotten_flesh" to listOf(MobEffectInstance(MobEffects.POISON, 400, 0) to 0.8f),
        "spider_eye" to listOf(MobEffectInstance(MobEffects.POISON, 100, 0) to 1.0f)
    )

    // ==================== ICPM 新增食物数值 ====================

    val DOUGH = food(2, 0.4f)
    val CHEESE = food(3, 0.6f)
    val CHOCOLATE = food(3, 0.6f)
    val ICE_CREAM = food(5, 0.8f)
    val SORBET = food(4, 0.8f)
    val MASHED_POTATO = food(12, 0.8f)
    val BEEF_STEW = bowlFood(16, 0.8f)
    val CHICKEN_SOUP = bowlFood(10, 0.8f)
    val VEGETABLE_SOUP = bowlFood(7, 0.6f)
    val VEGETABLE_SOUP_CREAM = bowlFood(7, 0.8f)
    val MUSHROOM_SOUP_CREAM = bowlFood(3, 0.8f)
    val PUMPKIN_SOUP = bowlFood(1, 0.5f)
    val SALAD = bowlFood(1, 0.5f)
    val PORRIDGE = food(4, 0.6f)
    val CEREAL = bowlFood(4, 0.6f)
    val ORANGE = food(2, 0.3f)
    val BANANA = food(2, 0.3f)
    val BLUEBERRY = food(1, 0.3f)
    val ONION = food(1, 0.3f)
    val WORM = food(1, 0.2f)
    val COOKED_WORM = food(1, 0.4f)
    val MILK_BOWL = bowlFood(1, 0.3f)
    val WATER_BOWL = bowlFood(0, 0.0f)

    /**
     * R196 独有 / 与原版有差异的进食效果，由 `LivingEntityUseItemEvent.Finish` 调用。
     *
     * 判决源（R196 `Item.java`）：
     *  - :228 chickenRaw  poison 20s / 概率 0.3
     *  - :230 rottenFlesh poison 20s / 概率 0.8
     *  - :238 spiderEye   poison 5s  / 概率 1.0
     * 1.6.4 药效时长单位是秒，按 20 tick/s 换算：20s→400 tick、5s→100 tick（与本表一致）。
     *
     * 口径记录：
     *  - `poisonous_potato`（:257, 5s/0.6）与原版 1.20.1 数值一致；`pufferfish` 是 1.13+
     *    平台新增物品，R196 不存在。这两项由原版 `FoodData.eat` 施加，这里不重复结算。
     *  - `rotten_flesh` 原版 1.20.1 给 HUNGER，R196 只给 POISON，故先移除原版 HUNGER。
     *  - `VANILLA_FOODS` 的 nutrition 已由 `ICPMFoodStats.FOOD_VALUES` 接管（同一张 R196
     *    表的另一份表达），本类不再重复施加数值，只负责上述效果差异。
     */
    @JvmStatic
    fun applyR196FoodEffects(player: Player, stack: ItemStack) {
        val path = BuiltInRegistries.ITEM.getKey(stack.item).path
        if (path == "rotten_flesh") {
            player.removeEffect(MobEffects.HUNGER)
        }
        if (path == "poisonous_potato" || path == "pufferfish") return
        val effects = VANILLA_FOOD_EFFECTS[path] ?: return
        for ((src, chance) in effects) {
            if (player.random.nextFloat() < chance) {
                player.addEffect(MobEffectInstance(src.effect, src.duration, src.amplifier))
            }
        }
    }
}
