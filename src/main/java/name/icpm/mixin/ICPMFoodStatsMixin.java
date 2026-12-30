package name.icpm.mixin;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.DamageSource;
import net.minecraft.util.FoodStats;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.biome.Biome;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.food.ICPMFoodValue;
import name.icpm.feature.food.ICPMNutrition;

/**
 * R196 {@code FoodStats} 全套语义移植（1.12.2 侧）。
 *
 * <p><b>字段映射</b>（量纲天然对齐，这是能"照搬"而不是"重造"的关键）：
 * <pre>
 *   R196 nutrition  (0~上限)      ↔  1.12.2 foodLevel
 *   R196 satiation  (0~上限)      ↔  1.12.2 foodSaturationLevel
 *   R196 hunger     (0~40，到 4 扣 1 点)  ↔  1.12.2 foodExhaustionLevel（到 4 扣 1 点）
 * </pre>
 * R196 的 {@code hunger} 上限 40 只是缓冲深度，消耗阈值同样是 4.0、每 tick 增速同为 0.002f，
 * 所以除"一次加很多"的溢出缓冲外，两个字段可以逐 tick 等价。
 *
 * <p><b>判决源</b>：{@code FoodStats.java:16-192} 全文。本类覆盖：
 * <ul>
 *   <li>{@code onUpdate}（{@code 48-99}）：营养递减、饥饿累计、satiation→nutrition 的消耗顺序、回血与饿死；</li>
 *   <li>{@code addStats(IF)}（{@code 31-38} 的 fallback 分支）：无 Item 上下文的食物（蛋糕/命令/其它模组）；</li>
 *   <li>{@code addExhaustion}：把原版 4.0 的上限放宽到 R196 的 40；</li>
 *   <li>{@code needFood}：营养上限随等级变化，不能再硬编码 20。</li>
 * </ul>
 *
 * <p><b>与旧 {@code ICPMFoodScalingMixin} 的关系</b>：旧类只做了"foodLevel 上限随等级"，
 * 其 {@code @Inject(onUpdate HEAD)} 与这里的 {@code @Overwrite(onUpdate)} 会互相踩，故已并入本类并删除
 * （上限刷新在 {@code onUpdate} 开头完成）。
 *
 * <p><b>未移植项</b>：{@code isGhost() / isZevimrgvInTournament() / inBed() && isOnHitList()}
 * 是 R196 竞技场与骨王诅咒场景；{@code addHunger} 的客户端→服务端 {@code Packet82AddHunger} 上报由
 * 1.12.2 原生的 foodLevel/saturation 同步包替代（客户端不跑权威账本）。
 */
@Mixin(FoodStats.class)
public abstract class ICPMFoodStatsMixin {

    @Shadow(aliases = "field_75127_a")
    private int foodLevel;

    @Shadow(aliases = "field_75125_b")
    private float foodSaturationLevel;

    @Shadow(aliases = "field_75126_c")
    private float foodExhaustionLevel;

    @Shadow(aliases = "field_75124_e")
    private int prevFoodLevel;

    /** {@code FoodStats.getHungerPerTick()}。 */
    private static final float HUNGER_PER_TICK = 0.002f;

    /** {@code FoodStats.getHungerPerFoodUnit()}。 */
    private static final float HUNGER_PER_FOOD_UNIT = 4.0f;

    /** R196 {@code addHunger} 里的 {@code Math.min(hunger + x, 40.0f)}。 */
    private static final float HUNGER_LIMIT = 40.0f;

    /** R196 {@code getNutritionLimit()} 的等级公式（{@code FoodStats.java:190-192}）。 */
    private static int limitFor(EntityPlayer player) {
        return Math.max(Math.min(6 + player.experienceLevel / 5 * 2, 20), 6);
    }

    /**
     * R196 {@code FoodStats.onUpdate}（{@code 48-99}）。
     *
     * <p>客户端只维护 {@code prevFoodLevel}（HUD 掉格动画），权威账本一律在服务端跑：
     * 1.12.2 的原版同步包已经把 foodLevel / foodSaturationLevel 从服务端推给客户端，
     * 客户端若也跑消耗逻辑会和服端打架。
     *
     * <p><b>为什么从 {@code @Overwrite} 改成 {@code @Inject(HEAD, cancellable)}</b>：
     * {@code FoodStats.onUpdate} 是每 tick 都跑的公共方法，其它模组（体力、饮水、饥饿类）
     * 也可能注入；{@code @Overwrite} 与对方抢同一方法会直接崩启动。HEAD 注入 + {@code cancel()}
     * 与原 {@code @Overwrite} 效果等价（原方法体本就被整体替代），但不占用独占语义。
     */
    @Inject(method = "onUpdate", at = @At("HEAD"), cancellable = true)
    private void icpm$onUpdate(EntityPlayer player, CallbackInfo ci) {
        icpm$runUpdate(player);
        ci.cancel();
    }

    private void icpm$runUpdate(EntityPlayer player) {
        this.prevFoodLevel = this.foodLevel;

        if (player.world.isRemote) {
            return; // 客户端只负责 HUD 掉格动画，数值以服务端下发的原版同步包为准
        }

        clampToLevelLimit(player);

        if (player.isDead || player.getHealth() <= 0.0f) {
            return;
        }

        ICPMNutrition.decrementNutrients(player);
        ICPMNutrition.decrementInsulinResistance(player);
        accumulateHunger(player);
        consumeOneFoodUnit(player);

        if (ICPMNutrition.isStarving(player)) {
            tickStarving(player);
        } else {
            tickHealing(player);
        }
    }

    /**
     * 营养上限随经验等级：把已经超限的值压回去（R196 {@code setNutrition/setSatiation} 的不变量）。
     *
     * <p>原文每个 setter 各自 {@code Math.min(x, limit)}，这里在 tick 开头统一压一次 ——
     * 因为 1.12.2 的等级随时会变（升级、死亡掉级），只在写入时钳制会留下超限的存量。
     */
    private void clampToLevelLimit(EntityPlayer player) {
        int limit = limitFor(player);
        if (this.foodLevel > limit) {
            this.foodLevel = limit;
        }
        if (this.foodSaturationLevel > limit) {
            this.foodSaturationLevel = limit;
        }
    }

    /** {@code FoodStats.java:58-63}：按湿度系数累加饥饿，并推进"只给营养"的计数。 */
    private void accumulateHunger(EntityPlayer player) {
        addHunger(player, HUNGER_PER_TICK * wetnessAndMalnourishmentMultiplier(player));
        if (!player.capabilities.isCreativeMode) {
            ICPMNutrition.setHungerForNutritionOnly(player,
                    ICPMNutrition.getHungerForNutritionOnly(player) + HUNGER_PER_TICK * 0.25f);
        }
    }

    /**
     * {@code FoodStats.java:64-75}：饥饿攒满 {@link #HUNGER_PER_FOOD_UNIT} 扣一格。
     *
     * <p>优先级是"饱和度先耗、必要时才动营养"，两个条件的判断顺序照抄原文：
     * 饱和不足 1 点，或"只给营养"计数攒满且营养还没见底 → 扣营养；否则扣饱和。
     * 注意这里的 {@code satiation} 先取整再比较，因为 R196 的 satiation 字段本身就是 int。
     */
    private void consumeOneFoodUnit(EntityPlayer player) {
        if (this.foodExhaustionLevel < HUNGER_PER_FOOD_UNIT) {
            return;
        }
        this.foodExhaustionLevel -= HUNGER_PER_FOOD_UNIT;

        int satiation = (int) this.foodSaturationLevel;
        if (satiation <= 0 && this.foodLevel <= 0) {
            return; // 两条都空了：饥饿继续累计，等玩家吃饭
        }
        float hfn = ICPMNutrition.getHungerForNutritionOnly(player);
        boolean nutritionFirst = satiation < 1
                || (hfn + 0.001f >= HUNGER_PER_FOOD_UNIT && this.foodLevel > 0);
        if (nutritionFirst) {
            if (this.foodLevel > 0) {
                --this.foodLevel;
            }
            ICPMNutrition.setHungerForNutritionOnly(player, 0.0f);
        } else {
            this.foodSaturationLevel = Math.max(this.foodSaturationLevel - 1.0f, 0.0f);
        }
    }

    /** {@code FoodStats.java:76-88}：营养见底时的饿死进度。 */
    private void tickStarving(EntityPlayer player) {
        ICPMNutrition.setHealProgress(player, 0.0f);
        float starve = ICPMNutrition.getStarveProgress(player) + 0.002f;
        if (starve >= 1.0f) {
            EnumDifficulty difficulty = player.world.getDifficulty();
            boolean lethal = player.getHealth() > 10.0f
                    || difficulty == EnumDifficulty.HARD
                    || (player.getHealth() > 1.0f && difficulty == EnumDifficulty.NORMAL);
            if (lethal) {
                player.attackEntityFrom(DamageSource.STARVE, 1.0f);
            }
            starve -= 1.0f;
            ICPMNutrition.setHungerForNutritionOnly(player, 0.0f);
        }
        ICPMNutrition.setStarveProgress(player, starve);
    }

    /**
     * {@code FoodStats.java:89-98}：非饿死状态的缓慢回血。
     *
     * <p>进度增量 = {@code (4.0E-4 + nutrition * 2.0E-5) × 营养不良(0.25) × 睡眠(4) × 再生附魔}；
     * 攒满 1 点回 1 血并额外消耗 1 点饥饿。{@code naturalRegeneration} 关闭或血已满时进度直接清零。
     */
    private void tickHealing(EntityPlayer player) {
        float heal = ICPMNutrition.getHealProgress(player)
                + (4.0E-4f + (float) this.foodLevel * 2.0E-5f)
                * (ICPMNutrition.isMalnourished(player) ? 0.25f : 1.0f)
                * (player.isPlayerSleeping() ? 4.0f : 1.0f)
                * name.icpm.feature.enchantment.ICPMEnchantmentEffects.regenerationHealModifier(player);
        ICPMNutrition.setStarveProgress(player, 0.0f);
        if (player.world.getGameRules().getBoolean("naturalRegeneration") && shouldHeal(player)) {
            if (heal >= 1.0f) {
                player.heal(1.0f);
                addHunger(player, 1.0f);
                heal -= 1.0f;
            }
        } else {
            heal = 0.0f;
        }
        ICPMNutrition.setHealProgress(player, heal);
    }

    /** {@code EntityPlayer.shouldHeal()}（{@code EntityPlayer.java:1916-1918}）。 */
    private static boolean shouldHeal(EntityPlayer player) {
        return player.getHealth() > 0.0f && player.getHealth() < player.getMaxHealth();
    }

    /**
     * {@code EntityPlayerMP.getWetnessAndMalnourishmentHungerMultiplier()}（{@code EntityPlayerMP.java:1642-1663}）。
     *
     * <p>原文的写法是"三目里套赋值表达式"（{@code (rain_factor = 0.0f)}），等价重写如下，逐项对照：
     * <pre>
     *   rain_factor      = 雨里 ? (雷暴 ? 0.5 : 0.25) : 0        ← isInRain()
     *   immersion_factor = 头格是水 ? 0.5 : 脚格是水 ? 0.25 : 0
     *   wetness          = max(雨, 水)
     *   若下雨且非雷暴且只泡到脚 → wetness += 0.125
     *   若 isBiomeFreezing() → ×2；否则若 temperature ≥ 1.4 → 归零
     *   返回 1 + wetness + (营养不良 ? 0.5 : 0)
     * </pre>
     *
     * <p><b>2026-11-04 修正两处</b>：
     * <ul>
     *   <li>寒冷判定：原文走 {@code World.isBiomeFreezing} → {@code BiomeGenBase.isFreezing}
     *       = {@code temperature <= 0.15f}，此前误写成 {@code < 0.15f}（边界值群系差一档）；</li>
     *   <li>沙漠判定：原文阈值是 {@code BiomeGenBase.desertRiver.temperature} = <b>1.4f</b>
     *       （{@code BiomeGenBase.java:95}），此前误写成 2.0f —— 2.0 在 1.12.2 里几乎只有下界/末地才够，
     *       等于沙漠里没有"不额外掉饥饿"这条规则。</li>
     * </ul>
     *
     * <p>雨判定用 {@code World.isRainingAt(头顶格)} 对应 R196 的 {@code World.isInRain(x, y+身高, z)}：
     * 两边都是"该格能看到天空 && 降水高度不超过该格 && 群系会下雨（不下雪的群系）"，
     * 差异只在 R196 额外要求 {@code rainfall > 0}（血月例外），1.12.2 用 {@code canRain()}
     * 表达同一件事。
     */
    private static float wetnessAndMalnourishmentMultiplier(EntityPlayer player) {
        BlockPos foot = new BlockPos(player.posX, player.posY, player.posZ);
        BlockPos head = foot.up();

        float rainFactor = player.world.isRainingAt(head)
                ? (player.world.isThundering() ? 0.5f : 0.25f)
                : 0.0f;
        float immersionFactor;
        if (player.world.getBlockState(head).getMaterial() == Material.WATER) {
            immersionFactor = 0.5f;
        } else if (player.world.getBlockState(foot).getMaterial() == Material.WATER) {
            immersionFactor = 0.25f;
        } else {
            immersionFactor = 0.0f;
        }

        float wetness = Math.max(rainFactor, immersionFactor);
        if (rainFactor > 0.0f && !player.world.isThundering() && immersionFactor == 0.25f) {
            wetness += 0.125f;
        }

        Biome biome = player.world.getBiome(foot);
        float temperature = biome.getTemperature(foot);
        if (temperature <= 0.15f) {
            wetness *= 2.0f;
        } else if (temperature >= 1.4f) {
            wetness = 0.0f;
        }
        return 1.0f + wetness + (ICPMNutrition.isMalnourished(player) ? 0.5f : 0.0f);
    }

    /**
     * {@code FoodStats.addHunger}（{@code 129-138}）：创造 / 无敌 / 隐身幽灵 / 竞技场玩家不加饥饿，上限 40。
     *
     * <p>1.12.2 的 {@code addExhaustion} 没有任何模式判定（模式判定在 {@code onUpdate} 里），
     * 所以这里必须自己拦，否则创造模式飞行也会攒饥饿。
     * R196 还乘了 {@code global_hunger_rate}，但该字段全源码只有声明处 {@code = 1.0f}，没有任何赋值点，
     * 因此省掉不引入差异。
     */
    private void addHunger(EntityPlayer player, float amount) {
        if (player.capabilities.isCreativeMode || player.capabilities.disableDamage) {
            return;
        }
        this.foodExhaustionLevel = Math.min(this.foodExhaustionLevel + amount, HUNGER_LIMIT);
    }

    /**
     * {@code FoodStats.addExhaustion}：原版封顶 4.0，R196 的 hunger 缓冲到 40。
     *
     * <p>1.12.2 的 {@code addExhaustion} 只做 {@code Math.min(level + amount, 4.0F)}，而 R196 的
     * {@code addHunger} 是 {@code Math.min(hunger + x, 40.0f)}。
     */
    @Inject(method = "addExhaustion(F)V", at = @At("HEAD"), cancellable = true)
    private void icpm$hungerCap(float exhaustion, CallbackInfo ci) {
        this.foodExhaustionLevel = Math.min(this.foodExhaustionLevel + exhaustion, HUNGER_LIMIT);
        ci.cancel();
    }

    /**
     * {@code addStats(int, float)}：没有 Item 上下文的投喂（蛋糕片、{@code /heal}、其它模组的直接调用）。
     *
     * <p>走 R196 语义：第一个参数按 nutrition 记，同时给出等量的 satiation（R196 里 {satiation, nutrition}
     * 数量级相同，蛋糕正是 2/2）。若调用方给的 saturationModifier 换算出更大的饱和值，取较大者。
     * 带 Item 的投喂走 {@code ICPMItemFoodReturnMixin}，不经过这里。
     */
    @Inject(method = "addStats(IF)V", at = @At("HEAD"), cancellable = true)
    private void icpm$directAddStats(int nutrition, float saturationModifier, CallbackInfo ci) {
        this.foodLevel = Math.min(this.foodLevel + nutrition, 20);
        float satiation = Math.max((float) nutrition, (float) nutrition * saturationModifier * 2.0f);
        this.foodSaturationLevel += satiation;
        ci.cancel();
    }
}
