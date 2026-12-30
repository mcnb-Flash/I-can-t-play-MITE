package name.icpm.feature.food;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.potion.Potion;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.math.MathHelper;

import name.icpm.ICPM;

/**
 * 玩家侧的 R196 营养账本。
 *
 * <p><b>为什么单独一个类</b>：R196 的 {@code FoodStats}（satiation / nutrition / hunger / heal_progress /
 * starve_progress）挂在玩家对象上，{@code EntityPlayerMP} 另有
 * {@code protein / essential_fats / phytonutrients / insulin_resistance(_level)} 四个字段，
 * 且它们分别写进玩家 NBT（{@code EntityPlayerMP.java:330-341}）。1.12.2 的 {@code FoodStats} 没有
 * 玩家引用、也没有这些字段，而 {@code FoodStats} 实例不在玩家 NBT 里持久化 —— 所以数据统一落到
 * {@code EntityPlayer.PERSISTED_NBT_TAG}（Forge 保证死亡/重生后保留），由 mixin 里的
 * {@code FoodStats} 覆盖方法读写。
 *
 * <p>这里只放「1.12.2 FoodStats 原生字段放不下」的部分：
 * <ul>
 *   <li>satiation → 沿用 {@code foodSaturationLevel}（见 ICPMFoodStatsMixin）；</li>
 *   <li>nutrition → 沿用 {@code foodLevel}；</li>
 *   <li>hunger → 沿用 {@code foodExhaustionLevel}（消费阈值同为 4.0，量纲天然对齐）；</li>
 *   <li>其余全部在此。</li>
 * </ul>
 *
 * <p>判决源：{@code FoodStats.java:101-119}（NBT 键）、{@code EntityPlayerMP.java:430-530}（营养与胰岛素）。
 */
public final class ICPMNutrition {

    /** 持久化子 tag 名（挂在 {@code PlayerPersisted} 下，避免与原版玩家 NBT 撞键）。 */
    private static final String TAG = "ICPMMiteFood";

    /** {@code EntityPlayerMP.java:452-462} setProtein/setEssentialFats/setPhytonutrients 的上限。 */
    public static final int NUTRIENT_LIMIT = 160000;

    private ICPMNutrition() {
    }

    /** 取得（必要时创建）持久化 compound。 */
    public static NBTTagCompound data(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!player.getEntityData().hasKey(EntityPlayer.PERSISTED_NBT_TAG)) {
            player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        }
        if (!persisted.hasKey(TAG)) {
            persisted.setTag(TAG, new NBTTagCompound());
        }
        return persisted.getCompoundTag(TAG);
    }

    // ───────────────────────── protein / fats / phyto ─────────────────────────

    public static int getProtein(EntityPlayer p) {
        return MathHelper.clamp(data(p).getInteger("protein"), 0, NUTRIENT_LIMIT);
    }

    public static int getEssentialFats(EntityPlayer p) {
        return MathHelper.clamp(data(p).getInteger("essential_fats"), 0, NUTRIENT_LIMIT);
    }

    public static int getPhytonutrients(EntityPlayer p) {
        return MathHelper.clamp(data(p).getInteger("phytonutrients"), 0, NUTRIENT_LIMIT);
    }

    public static void setProtein(EntityPlayer p, int v) {
        data(p).setInteger("protein", MathHelper.clamp(v, 0, NUTRIENT_LIMIT));
    }

    public static void setEssentialFats(EntityPlayer p, int v) {
        data(p).setInteger("essential_fats", MathHelper.clamp(v, 0, NUTRIENT_LIMIT));
    }

    public static void setPhytonutrients(EntityPlayer p, int v) {
        data(p).setInteger("phytonutrients", MathHelper.clamp(v, 0, NUTRIENT_LIMIT));
    }

    /** {@code EntityPlayerMP.java:430-446}：每 tick 三种营养各 -1（创造模式不减）。 */
    public static void decrementNutrients(EntityPlayer p) {
        if (p.capabilities.isCreativeMode) {
            return;
        }
        NBTTagCompound tag = data(p);
        int protein = tag.getInteger("protein");
        int fats = tag.getInteger("essential_fats");
        int phyto = tag.getInteger("phytonutrients");
        if (protein > 0) {
            tag.setInteger("protein", protein - 1);
        }
        if (fats > 0) {
            tag.setInteger("essential_fats", fats - 1);
        }
        if (phyto > 0) {
            tag.setInteger("phytonutrients", phyto - 1);
        }
    }

    /** {@code EntityPlayerMP.java:501-508} addNutrients。 */
    public static void addNutrients(EntityPlayer p, ICPMFoodValue v) {
        addProtein(p, v.proteinAmount());
        addEssentialFats(p, v.essentialFatsAmount());
        addPhytonutrients(p, v.phytonutrientsAmount());
    }

    /**
     * {@code EntityPlayerMP.java:501-508} 的 {@code addNutrients(Item)} 完整版。
     *
     * <p>它比 {@link #addNutrients(EntityPlayer, ICPMFoodValue)} 多一行特判：
     * {@code if (item == Item.seeds) addEssentialFats(2000);}。原因是 R196 的种子是
     * {@code ItemSeeds(39, 1, 0, false, true, false, ...)}——nutrition 为 0，所以
     * {@code getEssentialFats()}（= nutrition*8000）恒为 0，脂肪全靠这一行补。
     *
     * <p><b>1.12.2 平台说明</b>：本端 {@code minecraft:wheat_seeds} 是 {@code ItemSeeds}，不能吃，
     * 且右键被"种地"占用（R196 也是 {@code hasIngestionPriority = false}，吃种子要走 ctrl 路径）。
     * 这里按物品身份保留特判，将来种子有其它入口时立刻生效；当前不会触发。
     */
    public static void addNutrients(EntityPlayer p, ICPMFoodValue v, ItemStack eaten) {
        if (!eaten.isEmpty() && eaten.getItem() == Items.WHEAT_SEEDS) {
            addEssentialFats(p, 2000);
        }
        addNutrients(p, v);
    }

    public static void addProtein(EntityPlayer p, int delta) {
        setProtein(p, getProtein(p) + delta);
    }

    public static void addEssentialFats(EntityPlayer p, int delta) {
        setEssentialFats(p, getEssentialFats(p) + delta);
    }

    public static void addPhytonutrients(EntityPlayer p, int delta) {
        setPhytonutrients(p, getPhytonutrients(p) + delta);
    }

    /** {@code EntityPlayerMP.java:1392-1394}：蛋白质或植化素归零即营养不良。 */
    public static boolean isMalnourished(EntityPlayer p) {
        return getProtein(p) == 0 || getPhytonutrients(p) == 0;
    }

    // ───────────────────────── 胰岛素抵抗 ─────────────────────────

    public static int getInsulinResistance(EntityPlayer p) {
        return MathHelper.clamp(data(p).getInteger("insulin_resistance"), 0, ICPMInsulinResistanceLevel.RESISTANCE_LIMIT);
    }

    public static ICPMInsulinResistanceLevel getInsulinResistanceLevel(EntityPlayer p) {
        return ICPMInsulinResistanceLevel.byOrdinal(data(p).getInteger("insulin_resistance_level"));
    }

    public static boolean isInsulinResistant(EntityPlayer p) {
        return getInsulinResistanceLevel(p) != null;
    }

    /** {@code EntityPlayer.java:2754-2756}：无抵抗档，或该档仍可代谢糖。 */
    public static boolean canMetabolizeFoodSugars(EntityPlayer p) {
        ICPMInsulinResistanceLevel level = getInsulinResistanceLevel(p);
        return level == null || level.canMetabolizeFoodSugars();
    }

    /**
     * {@code EntityPlayerMP.java:462-483} setInsulinResistance：钳 0~192000，并按阈值刷新档位。
     *
     * <p>档位<b>只升不降</b>是 R196 的原意：抗性回落到更轻的档时取 {@code level.getNext()} 再升一档，
     * 只有抗性归零才清空档位。照搬，不做"合理化"。
     *
     * <p><b>2026-11-04 重构</b>：原文是四层嵌套 {@code if} 直接改字段，这里拆成
     * {@link #nextLevel}（纯函数，输入"当前档 + 新抗性"，输出"新档"）+ 一次赋值。
     * 每个输入组合的映射见该方法的表；同档时返回 {@code current}（原文此时不赋值，等价）。
     */
    public static void setInsulinResistance(EntityPlayer p, int resistance) {
        int clamped = MathHelper.clamp(resistance, 0, ICPMInsulinResistanceLevel.RESISTANCE_LIMIT);
        NBTTagCompound tag = data(p);
        tag.setInteger("insulin_resistance", clamped);
        ICPMInsulinResistanceLevel current = ICPMInsulinResistanceLevel.byOrdinal(
                tag.getInteger("insulin_resistance_level"));
        ICPMInsulinResistanceLevel next = nextLevel(current, clamped);
        tag.setInteger("insulin_resistance_level",
                next == null ? 0 : next.transmitOrdinal());
    }

    /**
     * {@code setInsulinResistance} 的档位状态转移（只看档位，不看抗性数值本身）。
     *
     * <table>
     *   <tr><th>抗性</th><th>算出的档 c</th><th>当前档 cur</th><th>R196 结果</th></tr>
     *   <tr><td>0</td><td>—</td><td>任意</td><td>null（清空）</td></tr>
     *   <tr><td>0&lt;r&lt;48000</td><td>null</td><td>null</td><td>null</td></tr>
     *   <tr><td>0&lt;r&lt;48000</td><td>null</td><td>非 null</td><td>mild</td></tr>
     *   <tr><td>r≥48000</td><td>c</td><td>null</td><td>c</td></tr>
     *   <tr><td>r≥48000</td><td>c</td><td>cur 比 c 轻</td><td>c</td></tr>
     *   <tr><td>r≥48000</td><td>c</td><td>cur 比 c 重</td><td>c.getNext()</td></tr>
     *   <tr><td>r≥48000</td><td>c</td><td>cur == c</td><td>不变（返回 cur）</td></tr>
     * </table>
     *
     * <p>"cur 比 c 重"那行取的是 <b>computed</b> 的下一档（原文 {@code insulin_resistance_level.getNext()}，
     * 局部变量就是 computed），不是当前档的下一档。这是"只升不降"真正生效的地方：
     * severe + 抗性掉进 moderate 区间 → moderate.getNext() = severe，档位原样打回去。
     *
     * <p>{@link ICPMInsulinResistanceLevel#getNext()} 在顶档返回自身而不是 {@code values()[ordinal + 1]}：
     * R196 那行会数组越界，只是"computed 为 severe 且 cur 更重"这个条件在只有三档时不可达，
     * 所以现网从未触发过。这里改成安全实现属于防呆，不影响任何可达路径的输出。
     */
    private static ICPMInsulinResistanceLevel nextLevel(ICPMInsulinResistanceLevel current, int resistance) {
        if (resistance == 0) {
            return null;
        }
        ICPMInsulinResistanceLevel computed = ICPMInsulinResistanceLevel.forResistance(resistance);
        if (computed == null) {
            return current == null ? null : ICPMInsulinResistanceLevel.MILD;
        }
        if (current == null || current.isLessSevereThan(computed)) {
            return computed;
        }
        if (current.isMoreSevereThan(computed)) {
            return computed.getNext();
        }
        return current;
    }

    /** {@code EntityPlayerMP.java:448-456}：每 tick -1（创造模式不减）。 */
    public static void decrementInsulinResistance(EntityPlayer p) {
        if (p.capabilities.isCreativeMode) {
            return;
        }
        int resistance = getInsulinResistance(p);
        if (resistance > 0) {
            setInsulinResistance(p, resistance - 1);
        }
    }

    /**
     * {@code EntityPlayerMP.java:522-530} addInsulinResistance：
     * 涨抵抗；若这次摄入糖 > 0 且已经处于抵抗态 → 混乱 400t（amplifier = 档位 ordinal），
     * severe 再追加中毒 {@code max(resistance/48, 100)}t。
     */
    public static void addInsulinResistance(EntityPlayer p, int delta) {
        setInsulinResistance(p, getInsulinResistance(p) + delta);
        if (delta > 0 && isInsulinResistant(p)) {
            ICPMInsulinResistanceLevel level = getInsulinResistanceLevel(p);
            p.addPotionEffect(new PotionEffect(Potion.getPotionFromResourceLocation("nausea"),
                    400, level.ordinal()));
            if (level.isSevere()) {
                p.addPotionEffect(new PotionEffect(Potion.getPotionFromResourceLocation("poison"),
                        Math.max(delta / 48, 100), 0));
            }
        }
    }

    // ───────────────────────── FoodStats 的浮点进度 ─────────────────────────

    public static float getHungerForNutritionOnly(EntityPlayer p) {
        return data(p).getFloat("hunger_for_nutrition_only");
    }

    public static void setHungerForNutritionOnly(EntityPlayer p, float v) {
        data(p).setFloat("hunger_for_nutrition_only", v);
    }

    public static float getHealProgress(EntityPlayer p) {
        return data(p).getFloat("heal_progress");
    }

    public static void setHealProgress(EntityPlayer p, float v) {
        data(p).setFloat("heal_progress", v);
    }

    public static float getStarveProgress(EntityPlayer p) {
        return data(p).getFloat("starve_progress");
    }

    public static void setStarveProgress(EntityPlayer p, float v) {
        data(p).setFloat("starve_progress", v);
    }

    // ───────────────────────── 派生判定 ─────────────────────────

    /** {@code EntityPlayer.java:1841-1843}：饱和度为 0 即"饿"。 */
    public static boolean isHungry(EntityPlayer p) {
        return getSatiation(p) == 0;
    }

    /** {@code EntityPlayer.java:1845-1847}：营养为 0 即"饿死边缘"（原版 foodLevel == 0）。 */
    public static boolean isStarving(EntityPlayer p) {
        return getNutrition(p) == 0;
    }

    /** {@code EntityPlayer.java:1853-1855} hasMaxFoodEnergy。 */
    public static boolean hasMaxFoodEnergy(EntityPlayer p) {
        return getSatiation(p) >= getSatiationLimit(p) && getNutrition(p) >= getNutritionLimit(p);
    }

    public static int getNutrition(EntityPlayer p) {
        return p.getFoodStats().getFoodLevel();
    }

    public static int getNutritionLimit(EntityPlayer p) {
        return Math.max(Math.min(6 + p.experienceLevel / 5 * 2, 20), 6);
    }

    public static int getSatiationLimit(EntityPlayer p) {
        return getNutritionLimit(p);
    }

    /** R196 {@code satiation} 是 int；1.12.2 用 {@code foodSaturationLevel}(float) 承载，取值向下取整。 */
    public static int getSatiation(EntityPlayer p) {
        return (int) p.getFoodStats().getSaturationLevel();
    }

    /**
     * {@code Item.getSatiation(EntityPlayer)}（{@code Item.java:1246-1253}）：
     * 玩家不能代谢糖时，含糖食物提供的饱腹度打折。
     */
    public static int effectiveSatiation(EntityPlayer p, ICPMFoodValue v) {
        if (!canMetabolizeFoodSugars(p) && v.sugar > 0) {
            if (v.sugar < 1000) {
                return v.satiation - 1;
            }
            return v.satiation - v.sugar / 1000;
        }
        return v.satiation;
    }

    /**
     * {@code EntityPlayer.java:1808-1813} canEatAndDrink：在水里且无法水下呼吸时不能吃喝，
     * 反胃（{@code Potion.confusion}）时也不能吃喝。
     *
     * <p>1.12.2 的 {@code EntityPlayer.canEat} 只判"饿不饿/是否无敌"，完全没有这两条，
     * 而 MITE 里"喝一口水就吃不下了""反胃期间吃不下"是很明显的手感。所以这条必须单独补。
     */
    public static boolean canEatAndDrink(EntityPlayer p) {
        if (p.isInsideOfMaterial(Material.WATER) && !p.canBreatheUnderwater()) {
            return false;
        }
        return !p.isPotionActive(MobEffects.NAUSEA);
    }

    /**
     * {@code EntityPlayer.java:1877-1908} canIngest —— 1.12.2 的"能不能吃"判定。
     *
     * <p>顺序与 R196 完全一致：
     * <ol>
     *   <li>{@code canEatAndDrink}：水里（不能呼吸）/ 反胃 → 一律不行；</li>
     *   <li>{@code isAlwaysEdible} 的食物（牛奶碗、金苹果类）直接放行，不吃数值判定；</li>
     *   <li>三值全零的食物（纯容器/无营养）放行；</li>
     *   <li>缺蛋白质就放行含蛋白质的，缺植化素就放行含植化素的（"想吃什么补什么"）；</li>
     *   <li>饱和未满：有饱腹度就吃；否则只在营养也满时拒绝；</li>
     *   <li>饱和已满：同时带饱腹度与营养的拒绝（吃不下正餐），纯营养食物放行；</li>
     *   <li>兜底：有营养且营养未满。</li>
     * </ol>
     *
     * <p><b>2026-11-04 修正</b>：第 6 条 R196 用的是 {@code this.getNutrition() > 0}（玩家当前营养），
     * 此前误写成了食物自带的 {@code nutrition > 0}，会让"饱和满 + 只带饱腹度的食物"被误判成可吃。
     */
    public static boolean canIngest(EntityPlayer p, ICPMFoodValue v, boolean alwaysEdible) {
        if (!canEatAndDrink(p)) {
            return false;
        }
        if (v == null || alwaysEdible) {
            return true;
        }
        if (v.satiation == 0 && v.nutrition == 0 && v.sugar == 0) {
            return true;
        }
        if (getProtein(p) < 1 && v.proteinAmount() > 0) {
            return true;
        }
        if (getPhytonutrients(p) < 1 && v.phytonutrientsAmount() > 0) {
            return true;
        }
        if (getSatiation(p) < getSatiationLimit(p)) {
            if (v.satiation > 0) {
                return true;
            }
            if (getNutrition(p) >= getNutritionLimit(p)) {
                return false;
            }
        } else if (v.satiation > 0 && getNutrition(p) > 0) {
            return false;
        }
        return v.nutrition > 0 && getNutrition(p) < getNutritionLimit(p);
    }

    /** 兼容旧调用点（无 {@code isAlwaysEdible} 上下文的路径按"非强制可食"处理）。 */
    public static boolean canIngest(EntityPlayer p, ICPMFoodValue v) {
        return canIngest(p, v, false);
    }

    /** 调试/日志用。 */
    public static String describe(EntityPlayer p) {
        ICPMInsulinResistanceLevel level = getInsulinResistanceLevel(p);
        return "sat=" + getSatiation(p) + "/" + getSatiationLimit(p)
                + " nut=" + getNutrition(p) + "/" + getNutritionLimit(p)
                + " protein=" + getProtein(p) + " fats=" + getEssentialFats(p)
                + " phyto=" + getPhytonutrients(p)
                + " insulin=" + getInsulinResistance(p)
                + (level == null ? "" : "(" + level.getUnlocalizedName() + ")");
    }

    /** 玩家登录/重生时把客户端那份数据打一遍日志，便于实测核对。 */
    public static void logState(EntityPlayer p, String reason) {
        if (p instanceof EntityPlayerMP) {
            ICPM.LOGGER.info("[ICPM] 营养账本[{}] {} {}", reason, p.getName(), describe(p));
        }
    }

    /**
     * 客户端收到服务端同步后的落地（{@code EntityClientPlayerMP} 那三个
     * {@code is_malnourished_in_*} 标记的等价物，{@code EntityClientPlayerMP.java:71-73}）。
     */
    public static void applyClientSync(EntityPlayer p, int protein, int essentialFats, int phytonutrients,
                                       int insulinResistance, int insulinLevelOrdinal) {
        NBTTagCompound tag = data(p);
        tag.setInteger("protein", MathHelper.clamp(protein, 0, NUTRIENT_LIMIT));
        tag.setInteger("essential_fats", MathHelper.clamp(essentialFats, 0, NUTRIENT_LIMIT));
        tag.setInteger("phytonutrients", MathHelper.clamp(phytonutrients, 0, NUTRIENT_LIMIT));
        tag.setInteger("insulin_resistance", MathHelper.clamp(insulinResistance, 0, ICPMInsulinResistanceLevel.RESISTANCE_LIMIT));
        tag.setInteger("insulin_resistance_level", insulinLevelOrdinal);
    }
}
