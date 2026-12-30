package name.icpm.common;

import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * R196 附魔难度系统（《附魔设定详细资料.xlsx》 + Enchantment/EnchantmentHelper 源码）。
 *
 * <p>核心公式（Enchantment.getMinEnchantmentLevelsCost）：
 * <pre>
 *   每级消耗难度 D = max(n − 10, 0) + n × (lvl − 1) + 1，n = 附魔前置难度
 *   经验值成本（附魔台三档显示）= 档位 × 100 XP
 * </pre>
 * 规则（xlsx 备注 A–F）：
 * - A 实际消耗难度 ≤ ⌊消耗经验×1.25/100⌋（10000 XP → 125）
 * - B 每多一个词条，总难度 +5（锋利5缴械4耐久5 = 41+5+31+5+41 = 123）
 * - D 精准采集等无级附魔视为 3 级 → 消耗难度 = 该难度 3 级值
 * - F 第 2 个及之后词条 50% 概率重置等级（除非无可选）
 *
 * <p>词条生成（EnchantmentHelper.buildEnchantmentList R196 算法）：
 * 预算难度 ×(0.75~1.25) 浮动 → 循环按 **weight 加权**抽取最高可达等级词条（冲突排除）
 * → 扣难度与 +5 → 至多 3 词条。
 */
public final class ICPMEnchantDifficulty {

    private ICPMEnchantDifficulty() {}

    /** 前置难度表（n）。key = 附魔注册 id path（1.21.11 vanilla + icpm）。未收录 → 10 */
    private static final Map<String, Integer> DIFFICULTY = new LinkedHashMap<>();

    private static void reg(String id, int n) {
        DIFFICULTY.put(id, n);
    }

    static {
        // 保护系 / 通用（vanilla）
        reg("protection", 10); reg("fire_protection", 10); reg("feather_falling", 10);
        reg("blast_protection", 10); reg("projectile_protection", 10);
        reg("respiration", 10); reg("aqua_affinity", 30); reg("thorns", 20);
        reg("sharpness", 10); reg("smite", 10); reg("bane_of_arthropods", 10);
        reg("knockback", 10); reg("fire_aspect", 20); reg("looting", 10);
        reg("efficiency", 10); reg("silk_touch", 30); reg("unbreaking", 10);
        reg("fortune", 10); reg("power", 10); reg("punch", 10); reg("flame", 20);
        reg("infinity", 10); reg("luck_of_the_sea", 10); reg("luck_of_the_sea", 10);
        reg("mending", 10); reg("sweeping_edge", 10);
        // ICPM 附魔（xlsx 表：回收/击晕/收获/砍树/吸血/速度/再生/灵活/敏捷/精准/中毒/缴械/劈裂/杀害/屠宰/耐久 等）
        reg("arrow_recovery", 10);   // 回收
        reg("stun", 15);             // 击晕
        reg("harvesting", 10);       // 收获
        reg("tree_felling", 10);     // 砍树
        reg("vampiric", 20);         // 吸血
        reg("speed", 10);            // 速度
        reg("regeneration", 20);     // 再生
        reg("free_action", 10);      // 灵活移动
        reg("quickness", 10);        // 敏捷
        reg("endurance", 10);        // 精准(命中率)类/耐力
        reg("poison", 10);           // 中毒
        reg("disarming", 10);        // 缴械
        reg("piercing", 10);         // 劈裂
        reg("true_flight", 10);      // 杀害(实体杀伤)/飞行
        reg("butchering", 10);       // 屠宰
        reg("fertility", 10);        // 收获扩展
        reg("fishing_fortune", 10);  // 饵钓
    }

    public static int difficulty(Identifier enchant) {
        return DIFFICULTY.getOrDefault(enchant.getPath(), 10);
    }

    /**
     * 附魔权重表（w）。R196 判决源：`EnumRarity.java:7-10`
     * （common=100 / uncommon=25 / rare=5 / epic=1）+ `Enchantment.java:194-231`
     * （每个附魔的 rarity）+ `Enchantment.java:95`（`weight = rarity.standard_weight`）。
     *
     * <p>消费者：{@link #buildList} 的加权抽取（R196 `EnchantmentHelper.java:265`
     * `WeightedRandom.getRandomItem(random, all_possible_enchantments.values())`，
     * 其中 `EnchantmentData.getWeight()` = `enchantment.getWeight()`）。
     */
    private static final Map<String, Integer> WEIGHT = new LinkedHashMap<>();

    private static void regW(String id, int w) {
        WEIGHT.put(id, w);
    }

    static {
        // common = 100（Enchantment.java:194,202,208,212,217,225）
        regW("protection", 100);
        regW("sharpness", 100);
        regW("efficiency", 100);
        regW("power", 100);
        regW("fishing_fortune", 100);
        regW("true_flight", 100);
        // uncommon = 25（Enchantment.java:195-198,203-204,205,207,210,213,215-216,218-219,223-224,229-231）
        regW("fire_protection", 25);
        regW("feather_falling", 25);
        regW("blast_protection", 25);
        regW("projectile_protection", 25);
        regW("smite", 25);
        regW("bane_of_arthropods", 25);
        regW("knockback", 25);
        regW("looting", 25);
        regW("unbreaking", 25);
        regW("punch", 25);
        regW("arrow_recovery", 25);
        regW("stun", 25);
        regW("fertility", 25);
        regW("tree_felling", 25);
        regW("free_action", 25);
        regW("quickness", 25);
        regW("harvesting", 25);
        regW("butchering", 25);
        regW("endurance", 25);
        // rare = 5（Enchantment.java:199-201,206,209,211,214,220,222,226-228）
        regW("respiration", 5);
        regW("aqua_affinity", 5);
        regW("thorns", 5);
        regW("fire_aspect", 5);
        regW("silk_touch", 5);
        regW("fortune", 5);
        regW("flame", 5);
        regW("speed", 5);
        regW("regeneration", 5);
        regW("poison", 5);
        regW("disarming", 5);
        regW("piercing", 5);
        // epic = 1（Enchantment.java:221）
        regW("vampiric", 1);
    }

    /** 附魔权重。R196 未收录（1.21 独有：mending / infinity / sweeping_edge / 1.21 新增等）→ 25（uncommon 中性档）。 */
    public static int weightOf(Identifier enchant) {
        Integer w = WEIGHT.get(enchant.getPath());
        return w == null ? 25 : w;
    }

    /**
     * 是否分级（无等级词条：精准采集/aqua_affinity/mending/infinity 视为 3 级）。
     * R196 Enchantment.hasLevels() = getNumLevels()>1，基类默认 numLevels=5；
     * true_flight 与 endurance 均未覆写 getNumLevels（EnchantmentTrueFlight/Endurance），
     * 故二者是**多级（5级）**，此前误列入"无级"导致难度成本/附魔等级按 3 档计算。
     */
    public static boolean hasLevels(Identifier enchant) {
        String p = enchant.getPath();
        return !(p.equals("silk_touch") || p.equals("aqua_affinity") || p.equals("mending")
                || p.equals("infinity"));
    }

    /**
     * R196 getMinEnchantmentLevelsCost：难度消耗。无级词条按 level=3 计。
     */
    public static int minCost(Identifier enchant, int level) {
        int n = difficulty(enchant);
        int lvl = hasLevels(enchant) ? Math.max(1, level) : 3;
        return Math.max(n - 10, 0) + n * (lvl - 1) + 1;
    }

    /**
     * R196 getExperienceCost：经验成本 = 档位(难度) × 100。
     */
    public static int experienceCost(int enchantmentLevels) {
        return enchantmentLevels * 100;
    }

    /**
     * R196 经验预算上限规则 A：可承受实际难度 = ⌊消耗经验 × 1.25 / 100⌋。
     */
    public static int difficultyBudgetFromXp(int spentXp) {
        return (int) ((long) spentXp * 125L / 10000L);
    }

    /**
     * R196 Enchantment.getLevelFromEnchantmentLevels：某档位难度下该附魔可达等级
     * （超出 0..max 或未达到门槛返回 0）。无级词条：档位在 (2n, 3n] 内视为 1。
     */
    public static int levelFromDifficulty(Identifier enchant, int difficultyLevels, int maxLevel) {
        int n = difficulty(enchant);
        if (hasLevels(enchant)) {
            if (difficultyLevels <= n - 10) {
                return 0;
            }
            int level = (difficultyLevels + n - 1) / n;
            return level < 1 || level > maxLevel ? 0 : level;
        }
        return (difficultyLevels > n * 2 && difficultyLevels <= n * 3) ? 1 : 0;
    }

    /** 词条：附魔 id + 等级 */
    public static final class Instance {
        public final Identifier enchant;
        public final int level;
        public Instance(Identifier enchant, int level) {
            this.enchant = enchant;
            this.level = level;
        }
    }

    /**
     * R196 buildEnchantmentList 忠实移植（含冲突剔除）。
     *
     * <p>与原版一致：每轮随机取词条前，先剔除与已选词条互斥（exclusive）的候选
     * （R196 {@code removeEnchantmentsFromMapThatConflict} + {@code Enchantment.canApplyTogether}），
     * 因此一次产出绝不会同时出现 保护+爆炸保护 / 锋利+亡灵杀手 等原版不可能组合。
     *
     * @param random    随机源
     * @param budget    预算难度（该档档位难度，非玩家经验）
     * @param pool      候选附魔（调用方已做 canEnchantItem 过滤），value=该词条最大等级
     * @param book      是否为书（书只产出 1 个词条）
     * @param conflicts 互斥判定：传入两词条返回 true 表示二者不能共存；可为 null（跳过互斥剔除）
     * @return 随机词条列表（最多 3 个，互斥保证）
     */
    public static List<Instance> buildList(RandomSource random, int budget,
                                           Map<Identifier, Integer> pool, boolean book,
                                           java.util.function.BiPredicate<Identifier, Identifier> conflicts) {
        if (budget < 1 || pool == null || pool.isEmpty()) {
            return List.of();
        }
        // randomness = 1 + (rand − 0.5) × 0.5 → ±25%
        float randomness = 1.0f + (random.nextFloat() - 0.5f) * 0.5f;
        int remaining = Math.max(1, (int) (budget * randomness));
        List<Instance> picked = new ArrayList<>();
        List<Identifier> keys = new ArrayList<>(pool.keySet());

        while (remaining > 0 && !keys.isEmpty()) {
            // R196 removeEnchantmentsFromMapThatConflict：先剔除与已选词条冲突（含同 id 自身）的候选
            if (!picked.isEmpty()) {
                keys.removeIf(k -> {
                    for (Instance p : picked) {
                        // 同 id 亦视为冲突（R196 canApplyTogether(this==other)=false）
                        if (p.enchant.equals(k) || (conflicts != null && conflicts.test(p.enchant, k))) {
                            return true;
                        }
                    }
                    return false;
                });
            }
            // 收集当前预算内可达词条 → 最高可达等级
            List<Identifier> affordable = new ArrayList<>();
            List<Integer> bestLevels = new ArrayList<>();
            for (Identifier id : keys) {
                int maxLvl = pool.get(id);
                int best = 0;
                for (int lvl = maxLvl; lvl > 0; lvl--) {
                    if (minCost(id, lvl) <= remaining) {
                        best = lvl;
                        break;
                    }
                }
                if (best > 0) {
                    affordable.add(id);
                    bestLevels.add(best);
                }
            }
            if (affordable.isEmpty()) {
                break;
            }
            // R196 EnchantmentHelper.java:265 —— WeightedRandom.getRandomItem(random, values)：
            // 候选按 weight 加权抽取（EnchantmentData.getWeight() = enchantment.getWeight()
            // = rarity.standard_weight）。此前是均匀 random.nextInt(size)，属真实偏差。
            int totalWeight = 0;
            for (Identifier id : affordable) {
                totalWeight += Math.max(0, weightOf(id));
            }
            int idx;
            if (totalWeight <= 0) {
                idx = random.nextInt(affordable.size());
            } else {
                int pick = random.nextInt(totalWeight);
                idx = affordable.size() - 1;
                int acc = 0;
                for (int i = 0; i < affordable.size(); i++) {
                    acc += Math.max(0, weightOf(affordable.get(i)));
                    if (pick < acc) {
                        idx = i;
                        break;
                    }
                }
            }
            Identifier enchant = affordable.get(idx);
            int level = bestLevels.get(idx);
            // F：第 2 个及以后词条 50% 重置等级
            if (picked.size() < 2 && affordable.size() > 1 && hasLevels(enchant) && random.nextInt(2) == 0) {
                level = random.nextInt(level) + 1;
            }
            picked.add(new Instance(enchant, level));
            remaining -= minCost(enchant, level);
            // B：每多一个词条额外 +5
            remaining -= 5;
            if (remaining < 5 || picked.size() > 2) {
                break;
            }
        }
        // 书只保留随机 1 个词条
        if (book && picked.size() > 1) {
            Instance keep = picked.get(random.nextInt(picked.size()));
            return List.of(keep);
        }
        return picked;
    }

    /** 兼容旧签名（无互斥剔除，仅供无 registry 上下文调用——不建议产出附魔使用） */
    public static List<Instance> buildList(RandomSource random, int budget,
                                           Map<Identifier, Integer> pool, boolean book) {
        return buildList(random, budget, pool, book, null);
    }
}
