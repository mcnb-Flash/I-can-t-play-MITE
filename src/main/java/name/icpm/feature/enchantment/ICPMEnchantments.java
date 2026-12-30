package name.icpm.feature.enchantment;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * ICPM 自定义附魔注册（1.12.2 端）。
 *
 * <p><b>1.12.2 附魔体系要点（javap 实测）</b>：
 * <ul>
 *   <li>附魔注册表 = {@code minecraft:enchantments}（Forge 的
 *       {@code RegistryNamespaced} 包装器），<b>会触发</b>
 *       {@link RegistryEvent.Register}{@code <Enchantment>} 事件
 *       （见 {@code GameData.fireRegistryEvents} 的注册表清单）；</li>
 *   <li>1.12.2 的附魔 NBT（{@code ItemStack.getEnchantmentTagList()}）存的是
 *       <b>数字 id</b>（{@code short}），经 {@code Enchantment.getEnchantmentID} /
 *       {@code Enchantment.getEnchantmentByID} 映射；
 *       注册表 id 上限 32766 → short 存得下；</li>
 *   <li>因此自定义附魔必须<b>先注册</b>，才能被铁砧/附魔台施加、
 *       写入 NBT 并被 {@code EnchantmentHelper.getEnchantmentLevel} 读回。</li>
 * </ul>
 *
 * <p><b>R196 判决源（1.6.4-MITE decompile，Enchantment.java 静态注册）</b>：
 * 全部 17 个 MITE 自定义附魔（含本文件移植的 17 个）。数值/类型/可附物品均逐条取自
 * {@code Enchantment<Name>.java} 与 {@code Enchantment.java}，无一项靠记忆。
 *
 * <p><b>为什么用静态 {@code @SubscribeEvent}</b>：与 {@link name.icpm.feature.items.ICPMItems}
 * 同款 —— 1.12.2 的 {@code @Mod.EventBusSubscriber} 对嵌套类/静态类不保证被扫描到，
 * 故由模组构造器把本类显式注册到 Forge 事件总线。
 */
public final class ICPMEnchantments {

    /** R196 {@code Enchantment.piercing} 的 1.12.2 对应物 */
    public static final ICPMPiercingEnchantment PIERCING = new ICPMPiercingEnchantment();

    /** R196 {@code Enchantment.free_action} 的 1.12.2 对应物 */
    public static final ICPMFreeActionEnchantment FREE_ACTION = new ICPMFreeActionEnchantment();

    /** R196 {@code Enchantment.stun}（id 80, uncommon, difficulty 15, 1~5 级, 仅 cudgel/war_hammer→剑代理） */
    public static final ICPMStunEnchantment STUN = new ICPMStunEnchantment();

    /** R196 {@code Enchantment.vampiric}（id 84, epic/VERY_RARE, difficulty 20, 1~5 级, 武器） */
    public static final ICPMVampiricEnchantment VAMPIRIC = new ICPMVampiricEnchantment();

    /** R196 {@code Enchantment.speed}（id 85, rare, difficulty 10, 1~5 级, 仅靴子） */
    public static final ICPMSpeedEnchantment SPEED = new ICPMSpeedEnchantment();

    /** R196 {@code Enchantment.regeneration}（id 86, rare, difficulty 20, 1~5 级, 仅胸甲/cuirass） */
    public static final ICPMRegenerationEnchantment REGENERATION = new ICPMRegenerationEnchantment();

    /** R196 {@code Enchantment.endurance}（id 95, uncommon, difficulty 10, 1~4 级, 仅胸甲/cuirass） */
    public static final ICPMEnduranceEnchantment ENDURANCE = new ICPMEnduranceEnchantment();

    /** R196 {@code Enchantment.butchering}（id 94, uncommon, difficulty 10, 1~3 级, 仅 knife/dagger→剑代理） */
    public static final ICPMButcheringEnchantment BUTCHERING = new ICPMButcheringEnchantment();

    /** R196 {@code Enchantment.fertility}（id 82, uncommon, difficulty 10, 1~5 级, 仅 hoe/mattock/scythe→hoe） */
    public static final ICPMFertilityEnchantment FERTILITY = new ICPMFertilityEnchantment();

    /** R196 {@code Enchantment.tree_felling}（id 83, uncommon, difficulty 10, 1~5 级, 仅 axe） */
    public static final ICPMTreeFellingEnchantment TREE_FELLING = new ICPMTreeFellingEnchantment();

    /** R196 {@code Enchantment.fishing_fortune}（id 81, common, difficulty 10, 1~5 级, 仅钓竿） */
    public static final ICPMFishingFortuneEnchantment FISHING_FORTUNE = new ICPMFishingFortuneEnchantment();

    /** R196 {@code Enchantment.arrow_recovery}（id 51, uncommon, difficulty 10, 1~5 级, 仅弓） */
    public static final ICPMArrowRecoveryEnchantment ARROW_RECOVERY = new ICPMArrowRecoveryEnchantment();

    /** R196 {@code Enchantment.poison}（id 90, rare, difficulty 10, 1~5 级, 仅弓） */
    public static final ICPMPoisonEnchantment POISON = new ICPMPoisonEnchantment();

    /** R196 {@code Enchantment.quickness}（id 88, uncommon, difficulty 10, 1~5 级, 仅弓） */
    public static final ICPMQuicknessEnchantment QUICKNESS = new ICPMQuicknessEnchantment();

    /** R196 {@code Enchantment.true_flight}（id 89, common, difficulty 10, 1~5 级, 仅弓） */
    public static final ICPMTrueFlightEnchantment TRUE_FLIGHT = new ICPMTrueFlightEnchantment();

    /** R196 {@code Enchantment.disarming}（id 91, rare, difficulty 10, 1~5 级, 仅剑） */
    public static final ICPMDisarmingEnchantment DISARMING = new ICPMDisarmingEnchantment();

    /** R196 {@code Enchantment.harvesting}（id 93, uncommon, difficulty 10, 1~5 级, 仅 scythe/hoe/mattock→hoe） */
    public static final ICPMHarvestingEnchantment HARVESTING = new ICPMHarvestingEnchantment();

    private ICPMEnchantments() {
    }

    /** 订阅 {@link RegistryEvent.Register}{@code <Enchantment>} 注册 ICPM 附魔。 */
    @SubscribeEvent
    public static void registerEnchantments(RegistryEvent.Register<Enchantment> event) {
        event.getRegistry().register(PIERCING);
        event.getRegistry().register(FREE_ACTION);
        event.getRegistry().register(STUN);
        event.getRegistry().register(VAMPIRIC);
        event.getRegistry().register(SPEED);
        event.getRegistry().register(REGENERATION);
        event.getRegistry().register(ENDURANCE);
        event.getRegistry().register(BUTCHERING);
        event.getRegistry().register(FERTILITY);
        event.getRegistry().register(TREE_FELLING);
        event.getRegistry().register(FISHING_FORTUNE);
        event.getRegistry().register(ARROW_RECOVERY);
        event.getRegistry().register(POISON);
        event.getRegistry().register(QUICKNESS);
        event.getRegistry().register(TRUE_FLIGHT);
        event.getRegistry().register(DISARMING);
        event.getRegistry().register(HARVESTING);
    }

    /**
     * R196 {@code Enchantment.getLevelFraction(item_stack)} 的 1.12.2 实现：
     * 有该附魔 → {@code level / numLevels}（R196 的 {@code getNumLevels()} = 5）；无 → 0。
     *
     * @param stack 待查询的物品
     * @return 附魔等级分数（0 表示无该附魔）
     */
    public static float getLevelFraction(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0.0F;
        }
        int level = EnchantmentHelper.getEnchantmentLevel(PIERCING, stack);
        if (level <= 0) {
            return 0.0F;
        }
        return (float) level / (float) ICPMPiercingEnchantment.MAX_LEVEL;
    }

    /**
     * R196 {@code Damage.applyTargetDefenseModifiers} 中的穿刺量：
     * {@code Enchantment.piercing.getLevelFraction(被攻击物) × 5.0f}。
     *
     * @param stack 攻击者手中的武器（被攻击物 = 造成本次伤害的物品）
     * @return 削去的护甲点数
     */
    public static float getPiercingPoints(ItemStack stack) {
        return getLevelFraction(stack) * ICPMPiercingEnchantment.PIERCING_SCALE;
    }

    /** 自检用：穿刺附魔是否已注册进附魔注册表。 */
    public static boolean isRegistered() {
        return Enchantment.getEnchantmentByLocation("icpm:piercing") == PIERCING;
    }

    /** 自检用：自由行动附魔是否已注册进附魔注册表。 */
    public static boolean isFreeActionRegistered() {
        return Enchantment.getEnchantmentByLocation("icpm:free_action") == FREE_ACTION;
    }

    /** 自检用：17 个 ICPM 自定义附魔是否全部注册进附魔注册表。 */
    public static boolean isAllRegistered() {
        return Enchantment.getEnchantmentByLocation("icpm:piercing") == PIERCING
                && Enchantment.getEnchantmentByLocation("icpm:free_action") == FREE_ACTION
                && Enchantment.getEnchantmentByLocation("icpm:stun") == STUN
                && Enchantment.getEnchantmentByLocation("icpm:vampiric") == VAMPIRIC
                && Enchantment.getEnchantmentByLocation("icpm:speed") == SPEED
                && Enchantment.getEnchantmentByLocation("icpm:regeneration") == REGENERATION
                && Enchantment.getEnchantmentByLocation("icpm:endurance") == ENDURANCE
                && Enchantment.getEnchantmentByLocation("icpm:butchering") == BUTCHERING
                && Enchantment.getEnchantmentByLocation("icpm:fertility") == FERTILITY
                && Enchantment.getEnchantmentByLocation("icpm:tree_felling") == TREE_FELLING
                && Enchantment.getEnchantmentByLocation("icpm:fishing_fortune") == FISHING_FORTUNE
                && Enchantment.getEnchantmentByLocation("icpm:arrow_recovery") == ARROW_RECOVERY
                && Enchantment.getEnchantmentByLocation("icpm:poison") == POISON
                && Enchantment.getEnchantmentByLocation("icpm:quickness") == QUICKNESS
                && Enchantment.getEnchantmentByLocation("icpm:true_flight") == TRUE_FLIGHT
                && Enchantment.getEnchantmentByLocation("icpm:disarming") == DISARMING
                && Enchantment.getEnchantmentByLocation("icpm:harvesting") == HARVESTING;
    }
}
