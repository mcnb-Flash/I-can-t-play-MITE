package name.icpm.common

import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource

/**
 * R196 附魔难度系统（《附魔设定详细资料.xlsx》 + Enchantment/EnchantmentHelper 源码；Forge 1.20.1）。
 *
 * 每级消耗难度 D = max(n − 10, 0) + n × (lvl − 1) + 1，n = 附魔前置难度；经验值成本 = 档位 × 100 XP。
 * 词条生成：预算难度 ×(0.75~1.25) 浮动 → 按 weight 加权抽取最高可达等级词条（冲突排除）→ 至多 3 词条。
 */
object ICPMEnchantDifficulty {

    private val DIFFICULTY: MutableMap<String, Int> = LinkedHashMap()
    private val WEIGHT: MutableMap<String, Int> = LinkedHashMap()

    init {
        // 前置难度表（n）；未收录 → 10
        DIFFICULTY["protection"] = 10; DIFFICULTY["fire_protection"] = 10; DIFFICULTY["feather_falling"] = 10
        DIFFICULTY["blast_protection"] = 10; DIFFICULTY["projectile_protection"] = 10
        DIFFICULTY["respiration"] = 10; DIFFICULTY["aqua_affinity"] = 30; DIFFICULTY["thorns"] = 20
        DIFFICULTY["sharpness"] = 10; DIFFICULTY["smite"] = 10; DIFFICULTY["bane_of_arthropods"] = 10
        DIFFICULTY["knockback"] = 10; DIFFICULTY["fire_aspect"] = 20; DIFFICULTY["looting"] = 10
        DIFFICULTY["efficiency"] = 10; DIFFICULTY["silk_touch"] = 30; DIFFICULTY["unbreaking"] = 10
        DIFFICULTY["fortune"] = 10; DIFFICULTY["power"] = 10; DIFFICULTY["punch"] = 10; DIFFICULTY["flame"] = 20
        DIFFICULTY["infinity"] = 10; DIFFICULTY["luck_of_the_sea"] = 10
        DIFFICULTY["mending"] = 10; DIFFICULTY["sweeping_edge"] = 10
        // ICPM 附魔
        DIFFICULTY["arrow_recovery"] = 10; DIFFICULTY["stun"] = 15; DIFFICULTY["harvesting"] = 10
        DIFFICULTY["tree_felling"] = 10; DIFFICULTY["vampiric"] = 20; DIFFICULTY["speed"] = 10
        DIFFICULTY["regeneration"] = 20; DIFFICULTY["free_action"] = 10; DIFFICULTY["quickness"] = 10
        DIFFICULTY["endurance"] = 10; DIFFICULTY["poison"] = 10; DIFFICULTY["disarming"] = 10
        DIFFICULTY["piercing"] = 10; DIFFICULTY["true_flight"] = 10; DIFFICULTY["butchering"] = 10
        DIFFICULTY["fertility"] = 10; DIFFICULTY["fishing_fortune"] = 10

        // 权重表（R196 EnumRarity：common=100/uncommon=25/rare=5/epic=1）；未收录 → 25
        WEIGHT["protection"] = 100; WEIGHT["sharpness"] = 100; WEIGHT["efficiency"] = 100
        WEIGHT["power"] = 100; WEIGHT["fishing_fortune"] = 100; WEIGHT["true_flight"] = 100
        WEIGHT["fire_protection"] = 25; WEIGHT["feather_falling"] = 25; WEIGHT["blast_protection"] = 25
        WEIGHT["projectile_protection"] = 25; WEIGHT["smite"] = 25; WEIGHT["bane_of_arthropods"] = 25
        WEIGHT["knockback"] = 25; WEIGHT["looting"] = 25; WEIGHT["unbreaking"] = 25; WEIGHT["punch"] = 25
        WEIGHT["arrow_recovery"] = 25; WEIGHT["stun"] = 25; WEIGHT["fertility"] = 25
        WEIGHT["tree_felling"] = 25; WEIGHT["free_action"] = 25; WEIGHT["quickness"] = 25
        WEIGHT["harvesting"] = 25; WEIGHT["butchering"] = 25; WEIGHT["endurance"] = 25
        WEIGHT["respiration"] = 5; WEIGHT["aqua_affinity"] = 5; WEIGHT["thorns"] = 5
        WEIGHT["fire_aspect"] = 5; WEIGHT["silk_touch"] = 5; WEIGHT["fortune"] = 5; WEIGHT["flame"] = 5
        WEIGHT["speed"] = 5; WEIGHT["regeneration"] = 5; WEIGHT["poison"] = 5
        WEIGHT["disarming"] = 5; WEIGHT["piercing"] = 5
        WEIGHT["vampiric"] = 1
    }

    /** 附魔前置难度（未收录 → 10）。 */
    fun difficulty(enchant: ResourceLocation): Int = DIFFICULTY.getOrDefault(enchant.path, 10)

    /** 附魔权重（未收录 → 25）。 */
    fun weightOf(enchant: ResourceLocation): Int = WEIGHT[enchant.path] ?: 25

    /** 是否分级（无等级词条视为 3 级）。 */
    fun hasLevels(enchant: ResourceLocation): Boolean {
        val p = enchant.path
        return !(p == "silk_touch" || p == "aqua_affinity" || p == "mending" ||
            p == "infinity" || p == "true_flight" || p == "endurance")
    }

    /** R196 getMinEnchantmentLevelsCost：难度消耗。无级词条按 level=3 计。 */
    fun minCost(enchant: ResourceLocation, level: Int): Int {
        val n = difficulty(enchant)
        val lvl = if (hasLevels(enchant)) maxOf(1, level) else 3
        return maxOf(n - 10, 0) + n * (lvl - 1) + 1
    }

    /** R196 getExperienceCost：经验成本 = 档位(难度) × 100。 */
    fun experienceCost(enchantmentLevels: Int): Int = enchantmentLevels * 100

    /** R196 经验预算上限规则 A：可承受实际难度 = ⌊消耗经验 × 1.25 / 100⌋。 */
    fun difficultyBudgetFromXp(spentXp: Int): Int = (spentXp.toLong() * 125L / 10000L).toInt()

    /** R196 getLevelFromEnchantmentLevels：某档位难度下该附魔可达等级（超出 0..max 或未达门槛返回 0）。 */
    fun levelFromDifficulty(enchant: ResourceLocation, difficultyLevels: Int, maxLevel: Int): Int {
        val n = difficulty(enchant)
        if (hasLevels(enchant)) {
            if (difficultyLevels <= n - 10) return 0
            val level = (difficultyLevels + n - 1) / n
            return if (level < 1 || level > maxLevel) 0 else level
        }
        return if (difficultyLevels > n * 2 && difficultyLevels <= n * 3) 1 else 0
    }

    /** 词条：附魔 id + 等级 */
    class Instance(val enchant: ResourceLocation, val level: Int)

    /**
     * R196 buildEnchantmentList 忠实移植（含冲突剔除、weight 加权抽取、每词条 +5、书只 1 词条）。
     * @param conflicts 互斥判定（true = 不能共存）；null 跳过互斥剔除。
     */
    fun buildList(
        random: RandomSource,
        budget: Int,
        pool: Map<ResourceLocation, Int>,
        book: Boolean,
        conflicts: ((ResourceLocation, ResourceLocation) -> Boolean)?
    ): List<Instance> {
        if (budget < 1 || pool.isEmpty()) return emptyList()
        val randomness = 1.0f + (random.nextFloat() - 0.5f) * 0.5f
        var remaining = maxOf(1, (budget * randomness).toInt())
        val picked = ArrayList<Instance>()
        val keys = ArrayList(pool.keys)

        while (remaining > 0 && keys.isNotEmpty()) {
            if (picked.isNotEmpty()) {
                keys.removeAll { k ->
                    picked.any { p -> p.enchant == k || (conflicts != null && conflicts(p.enchant, k)) }
                }
            }
            val affordable = ArrayList<ResourceLocation>()
            val bestLevels = ArrayList<Int>()
            for (id in keys) {
                val maxLvl = pool[id] ?: continue
                var best = 0
                for (lvl in maxLvl downTo 1) {
                    if (minCost(id, lvl) <= remaining) { best = lvl; break }
                }
                if (best > 0) { affordable.add(id); bestLevels.add(best) }
            }
            if (affordable.isEmpty()) break

            val totalWeight = affordable.sumOf { maxOf(0, weightOf(it)) }
            val idx = if (totalWeight <= 0) {
                random.nextInt(affordable.size)
            } else {
                val pick = random.nextInt(totalWeight)
                var found = affordable.size - 1
                var acc = 0
                for (i in affordable.indices) {
                    acc += maxOf(0, weightOf(affordable[i]))
                    if (pick < acc) { found = i; break }
                }
                found
            }
            val enchant = affordable[idx]
            var level = bestLevels[idx]
            // F：第 2 个及以后词条 50% 重置等级
            if (picked.size < 2 && affordable.size > 1 && hasLevels(enchant) && random.nextInt(2) == 0) {
                level = random.nextInt(level) + 1
            }
            picked.add(Instance(enchant, level))
            remaining -= minCost(enchant, level)
            remaining -= 5 // B：每多一个词条 +5
            if (remaining < 5 || picked.size > 2) break
        }
        if (book && picked.size > 1) {
            return listOf(picked[random.nextInt(picked.size)])
        }
        return picked
    }

    /** 兼容旧签名（无互斥剔除）。 */
    fun buildList(random: RandomSource, budget: Int, pool: Map<ResourceLocation, Int>, book: Boolean): List<Instance> =
        buildList(random, budget, pool, book, null)
}
