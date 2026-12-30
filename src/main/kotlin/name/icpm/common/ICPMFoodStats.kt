package name.icpm.common

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.Difficulty
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.level.GameRules
import net.minecraft.tags.FluidTags
import name.icpm.ICPM
import java.util.UUID

/**
 * R196 FoodStats 饱食度系统忠实移植（satiation 饱腹 + nutrition 营养 + hunger 饥饿累积；Forge 1.20.1）。
 *
 * 与原版 foodLevel/saturation/exhaustion 模型的区别见各字段注释。载体：每玩家状态存于
 * WeakHashMap（load/save 由 ICPMFoodStatsNbtForgeMixin 在 Player.addAdditionalSaveData /
 * readAdditionalSaveData 挂钩到玩家根标签 "icpm_food_stats"；重生/换维度另由 PlayerEvent.Clone 搬运）。
 */
object ICPMFoodStats {

    const val HUNGER_PER_TICK = 0.002f
    const val HUNGER_PER_FOOD_UNIT = 4.0f
    const val STARVE_PROGRESS_PER_TICK = 0.002f
    const val HEAL_BASE = 0.0004f
    const val HEAL_PER_NUTRITION = 0.00002f
    const val FREEZING_TEMPERATURE = 0.15f
    const val SCORCHING_TEMPERATURE = 1.4f
    const val REGEN_MODIFIER_PER_LEVEL = 0.5f

    class State {
        var satiation = 0
        var nutrition = 0
        var hunger = 0f
        var hungerForNutritionOnly = 0f
        var healProgress = 0f
        var starveProgress = 0f
    }

    private val states = java.util.WeakHashMap<UUID, State>()

    private fun get(player: Player): State =
        states.computeIfAbsent(player.uuid) {
            val s = State()
            val limit = PlayerStatsManager.calculateMaxFood(player.experienceLevel)
            s.satiation = limit
            s.nutrition = limit
            s
        }

    @JvmStatic
    fun getSatiation(player: Player): Int = get(player).satiation

    @JvmStatic
    fun getNutrition(player: Player): Int = get(player).nutrition

    @JvmStatic
    fun getNutritionLimit(player: Player): Int = PlayerStatsManager.calculateMaxFood(player.experienceLevel)

    fun addSatiation(player: Player, amount: Int) {
        val s = get(player)
        s.satiation = (s.satiation + amount).coerceAtMost(getNutritionLimit(player))
    }

    fun addNutrition(player: Player, amount: Int) {
        val s = get(player)
        s.nutrition = (s.nutrition + amount).coerceAtMost(getNutritionLimit(player))
    }

    /** R196 FoodStats.setSatiation/setNutrition(check_limit=true)：等级下降时按新上限钳制双槽 */
    @JvmStatic
    fun clampToLimit(player: Player, limit: Int = getNutritionLimit(player)) {
        val s = get(player)
        s.satiation = s.satiation.coerceIn(0, limit)
        s.nutrition = s.nutrition.coerceIn(0, limit)
    }

    // ===== R196 食物数值表 =====
    private val FOOD_VALUES: Map<String, Pair<Int, Int>> = mapOf(
        "apple" to (2 to 1),
        "golden_apple" to (2 to 1),
        "bread" to (8 to 2),
        "porkchop" to (4 to 4),
        "cooked_porkchop" to (8 to 8),
        "cod" to (3 to 3),
        "cooked_cod" to (6 to 6),
        "salmon" to (3 to 3),
        "cooked_salmon" to (10 to 10),
        "beef" to (5 to 5),
        "cooked_beef" to (10 to 10),
        "chicken" to (3 to 3),
        "cooked_chicken" to (6 to 6),
        "cookie" to (3 to 1),
        "melon_slice" to (1 to 1),
        "carrot" to (1 to 2),
        "golden_carrot" to (1 to 2),
        "potato" to (3 to 1),
        "baked_potato" to (6 to 2),
        "poisonous_potato" to (2 to 0),
        "mushroom_stew" to (2 to 4),
        "rotten_flesh" to (2 to 1),
        "beetroot" to (2 to 1),
        "beetroot_soup" to (2 to 2),
        "pumpkin_pie" to (4 to 2),
        "sweet_berries" to (1 to 1),
        "glow_berries" to (1 to 1),
        "dried_kelp" to (1 to 1),
        "honey_bottle" to (2 to 1),
        "suspicious_stew" to (3 to 2),
        "tropical_fish" to (1 to 1),
        "pufferfish" to (1 to 0),
        // R196 可食用、1.20.1 原版无 FoodProperties 的 6 个物品（R196ConsumableItemsForgeMixin 接入）
        // 出处：R196 Item.java:162/216/224/225/235、ItemEgg.java:17
        "wheat_seeds" to (1 to 0),
        "pumpkin_seeds" to (1 to 2),
        "melon_seeds" to (1 to 1),
        "nether_wart" to (1 to 1),
        "sugar" to (1 to 0),
        "egg" to (1 to 3)
    )

    /** 进食：R196 addFoodValue（satiation + nutrition），不引入原版 foodLevel/saturation 数值 */
    @JvmStatic
    fun onFoodEaten(player: Player, stack: ItemStack) {
        val path = BuiltInRegistries.ITEM.getKey(stack.item)?.path ?: return
        val (sat, nut) = FOOD_VALUES[path] ?: defaultValues(stack)
        addSatiation(player, sat)
        addNutrition(player, nut)
    }

    private fun defaultValues(stack: ItemStack): Pair<Int, Int> {
        // 1.20.1 无 DataComponents.FOOD；用原版 FoodProperties.nutrition
        val base = stack.item.foodProperties?.nutrition ?: 0
        return base to maxOf(1, base / 2)
    }

    /** R196 FoodStats.onUpdate 每 tick 调用（仅服务端） */
    @JvmStatic
    fun tick(player: Player) {
        if (!player.isAlive) return
        val s = get(player)
        val malnourished = PlayerNutritionManager.getNutrition(player).isMalnourished()
        addHunger(player, s, HUNGER_PER_TICK * hungerMultiplier(player))
        if (!player.abilities.instabuild) {
            s.hungerForNutritionOnly += HUNGER_PER_TICK * 0.25f
        }
        if (s.hunger >= HUNGER_PER_FOOD_UNIT) {
            s.hunger -= HUNGER_PER_FOOD_UNIT
            if (s.satiation > 0 || s.nutrition > 0) {
                if (s.satiation < 1 || (s.hungerForNutritionOnly + 0.001f >= HUNGER_PER_FOOD_UNIT && s.nutrition > 0)) {
                    s.nutrition--
                    s.hungerForNutritionOnly = 0f
                } else {
                    s.satiation--
                }
            }
        }
        // ===== 饥饿伤害：R196 isStarving = nutrition==0 =====
        if (s.nutrition <= 0) {
            s.healProgress = 0f
            s.starveProgress += STARVE_PROGRESS_PER_TICK
            if (s.starveProgress >= 1f) {
                val difficulty = player.level().difficulty
                if (player.health > 10f || difficulty == Difficulty.HARD
                    || (player.health > 1f && difficulty == Difficulty.NORMAL)
                ) {
                    player.hurt(player.level().damageSources().starve(), 1f)
                }
                s.starveProgress -= 1f
                s.hungerForNutritionOnly = 0f
            }
        } else {
            // ===== 自然回血（R196 heal_progress，nutrition 驱动） =====
            s.healProgress += (HEAL_BASE + s.nutrition * HEAL_PER_NUTRITION) *
                (if (malnourished) 0.25f else 1f) *
                (if (player.isSleeping) 4f else 1f) *
                regenerationMultiplier(player)
            s.starveProgress = 0f
            val serverLevel = player.level() as? ServerLevel
            val naturalRegeneration = serverLevel != null &&
                serverLevel.gameRules.getBoolean(GameRules.RULE_NATURAL_REGENERATION)
            if (naturalRegeneration && player.health > 0f && player.health < player.maxHealth) {
                if (s.healProgress >= 1f) {
                    ICPMHealProgressManager.beginHealing()
                    player.heal(1f)
                    ICPMHealProgressManager.endHealing()
                    addHunger(player, s, 1f)
                    s.healProgress -= 1f
                }
            } else {
                s.healProgress = 0f
            }
        }
        syncToFoodData(player, s)
    }

    /** R196 getWetnessAndMalnourishmentHungerMultiplier：1 + 潮湿系数 + (营养不良 ? 0.5 : 0) */
    @JvmStatic
    fun hungerMultiplier(player: Player): Float {
        val level = player.level()
        val pos = player.blockPosition()
        val thundering = level.isThundering
        val inRain = level.isRainingAt(pos)
        val rainFactor = if (inRain) (if (thundering) 0.5f else 0.25f) else 0f
        val immersionFactor = when {
            level.getFluidState(pos.above()).`is`(FluidTags.WATER) -> 0.5f
            level.getFluidState(pos).`is`(FluidTags.WATER) -> 0.25f
            else -> 0f
        }
        var wetness = maxOf(rainFactor, immersionFactor)
        if (inRain && !thundering && immersionFactor == 0.25f) {
            wetness += 0.125f
        }
        val temperature = level.getBiome(pos).value().baseTemperature
        if (temperature <= FREEZING_TEMPERATURE) {
            wetness *= 2f
        } else if (temperature >= SCORCHING_TEMPERATURE) {
            wetness = 0f
        }
        val malnourishment = if (PlayerNutritionManager.getNutrition(player).isMalnourished()) 0.5f else 0f
        return 1f + wetness + malnourishment
    }

    /** R196 EnchantmentHelper.getRegenerationModifier(player) = 1.0 + 回血附魔等级 × 0.5 */
    @JvmStatic
    fun regenerationMultiplier(player: Player): Float {
        val key = ResourceKey.create(
            Registries.ENCHANTMENT,
            ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "regeneration")
        )
        val enchantment = player.level().registryAccess()
            .lookupOrThrow(Registries.ENCHANTMENT)
            .get(key)
            .orElse(null)
            ?.value()
            ?: return 1f
        val level = EnchantmentHelper.getEnchantmentLevel(enchantment, player)
        return 1f + level * REGEN_MODIFIER_PER_LEVEL
    }

    private fun addHunger(player: Player, s: State, amount: Float) {
        if (player.abilities.instabuild || player.abilities.invulnerable) return
        s.hunger = minOf(s.hunger + amount, 40f)
    }

    /** 同步显示：foodLevel=nutrition、saturationLevel=satiation */
    private fun syncToFoodData(player: Player, s: State) {
        val foodData = player.foodData
        if (foodData.foodLevel != s.nutrition) {
            foodData.foodLevel = s.nutrition
        }
        if (foodData.saturationLevel != s.satiation.toFloat()) {
            foodData.setSaturation(s.satiation.toFloat())
        }
    }

    // ===== NBT（随玩家 NBT 落盘） =====

    @JvmStatic
    fun load(player: Player, tag: net.minecraft.nbt.CompoundTag) {
        val s = get(player)
        val limit = getNutritionLimit(player)
        s.satiation = (if (tag.contains("icpm_satiation")) tag.getInt("icpm_satiation") else limit).coerceIn(0, limit)
        s.nutrition = (if (tag.contains("icpm_nutrition")) tag.getInt("icpm_nutrition") else limit).coerceIn(0, limit)
        s.hunger = if (tag.contains("icpm_hunger")) tag.getFloat("icpm_hunger") else 0f
        s.hungerForNutritionOnly = if (tag.contains("icpm_hunger_for_nutrition_only")) tag.getFloat("icpm_hunger_for_nutrition_only") else 0f
        s.healProgress = if (tag.contains("icpm_heal_progress")) tag.getFloat("icpm_heal_progress") else 0f
        s.starveProgress = if (tag.contains("icpm_starve_progress")) tag.getFloat("icpm_starve_progress") else 0f
    }

    @JvmStatic
    fun save(player: Player, tag: net.minecraft.nbt.CompoundTag) {
        val s = get(player)
        tag.putInt("icpm_satiation", s.satiation)
        tag.putInt("icpm_nutrition", s.nutrition)
        tag.putFloat("icpm_hunger", s.hunger)
        tag.putFloat("icpm_hunger_for_nutrition_only", s.hungerForNutritionOnly)
        tag.putFloat("icpm_heal_progress", s.healProgress)
        tag.putFloat("icpm_starve_progress", s.starveProgress)
    }
}
