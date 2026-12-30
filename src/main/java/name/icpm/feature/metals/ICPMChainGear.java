package name.icpm.feature.metals;

import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;
import name.icpm.feature.armor.ICPMR196Armor;

import java.util.ArrayList;
import java.util.List;

/**
 * R196 锁甲（chain mail）体系 —— 8 种金属 × 「锁链 + 四件套」。
 *
 * <p><b>为什么单独一个类</b>：铜锁甲早先跟随铜走 {@code feature/copper}，其余七种一直没有；
 * 而 {@link ICPMAdvancedMetals} 只生成「板甲（用锭）」一套。R196 的锁甲是**独立物品**
 * （{@code helmetChainSilver} / {@code plateChainSilver} / …），不是板甲的变体，
 * 数值与耐久都不同，所以在这里按 R196 表整批生成。
 *
 * <p><b>判决源</b>（{@code src_deobf/net/minecraft/src/}）：
 * <ul>
 *   <li>{@code Item.java}：每种金属都有 {@code chainX}（{@code ItemChain}，maxStackSize 8）
 *       与 {@code helmet/plate/legs/boots ChainX}（{@code ItemArmor(id, material, slot, true)}）；</li>
 *   <li>{@code ItemArmor.getMaterialProtection()}：rusted_iron 6 / copper 7 / silver 7 / gold 6 /
 *       iron 8 / ancient_metal 8 / mithril 9 / adamantium 10；<b>锁甲一律 −2</b>
 *       （故本表直接写扣完的值：4/5/5/4/6/6/7/8）；</li>
 *   <li>{@code ItemArmor.getMultipliedDurability()}：
 *       {@code N × EnumEquipmentMaterial.durability}，<b>锁甲不再 ×2</b>
 *       （N：头盔 5 / 胸甲 8 / 护腿 7 / 靴子 4）；</li>
 *   <li>{@code EnumEquipmentMaterial}：rusted_iron(4.0, 附魔 0) / copper(4.0, 30) / silver(4.0, 30) /
 *       gold(4.0, 50) / iron(8.0, 30) / ancient_metal(16.0, 40) / mithril(64.0, 100) /
 *       adamantium(256.0, 40)；</li>
 *   <li>{@code ItemArmor.getArmorTextureName()}（{@code ItemArmor.java:224}）：
 *       <b>铁 + 锁甲特判成 "chainmail"</b>，即直接吃原版 {@code chainmail_layer_1/2.png}，
 *       其余金属走 {@code <material>_chainmail_layer_N}；</li>
 *   <li>{@code RecipesMITE.nugget_based_items}：4 颗粒按十字排 1 条锁链；
 *       {@code chain_based_items}：1 条锁链拆回 4 颗粒（锈铁两边都没有，R196 就没给它配方）；</li>
 *   <li>{@code RecipesArmor}：锁链当材质件按头盔/胸甲/护腿/靴子的形状合成。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：1.12.2 原版 {@code Items.CHAINMAIL_*} 就是 R196 的「铁锁甲」，
 * 但它的原版耐久（165/240/225/195）远高于 R196 的 40/64/56/32，且减伤走百分比曲线。
 * 既然本端护甲减伤已整体换成 R196 线性体系，这里另建 {@code icpm:iron_chainmail_*}，
 * 直接引用原版 {@code minecraft:items/chainmail_*} 贴图，并把原版锁甲配方废弃
 * （见 {@code ICPMVanillaRecipeRemover}），避免出现两套铁锁甲。
 *
 * <p><b>1.12.2 护甲层贴图的命名空间</b>（{@code javap -c LayerArmorBase.getArmorResource}
 * 实证，字节码 offset 24-58）：取 {@code ArmorMaterial.getName()}，若含 {@code ':'} 则
 * 冒号前作为 domain、冒号后作为贴图名，否则 domain 默认 {@code minecraft}，
 * 最终拼 {@code <domain>:textures/models/armor/<name>_layer_<1|2>.png}。
 * 本端贴图在 {@code assets/icpm/}，故除铁（走原版 {@code chainmail}）外一律写
 * {@code "icpm:" + layerName}；不写前缀会静默变成紫黑缺失贴图。
 */
public final class ICPMChainGear {

    /** 一种金属的锁甲参数（数值全部来自 R196，见类注释）。 */
    private static final class Spec {
        final String name;        // 注册名前缀
        final int protection;     // 已扣 2 的锁甲减伤
        final int coef;           // EnumEquipmentMaterial.durability
        final int enchant;        // EnumEquipmentMaterial.enchantability
        final String layerName;   // 模型层贴图前缀（iron 特判 "chainmail"）

        Spec(String name, int protection, int coef, int enchant, String layerName) {
            this.name = name;
            this.protection = protection;
            this.coef = coef;
            this.enchant = enchant;
            this.layerName = layerName;
        }
    }

    private static final Spec[] SPECS = new Spec[]{
            // R196 顺序：rusted_iron / silver / gold / iron / ancient_metal / mithril / adamantium
            // （copper 已由 feature/copper 实现，不在此重复）
            new Spec("rusted_iron", 4, 4, 0, "rusted_iron_chainmail"),
            new Spec("silver", 5, 4, 30, "silver_chainmail"),
            new Spec("gold", 4, 4, 50, "gold_chainmail"),
            new Spec("iron", 6, 8, 30, "chainmail"),
            new Spec("ancient_metal", 6, 16, 40, "ancient_metal_chainmail"),
            new Spec("mithril", 7, 64, 100, "mithril_chainmail"),
            new Spec("adamantium", 8, 256, 40, "adamantium_chainmail"),
    };

    /** 部件：[后缀, 槽位, N]。N = R196 getNumComponentsForDurability。 */
    private static final Object[][] PIECES = {
            {"helmet", EntityEquipmentSlot.HEAD, 5},
            {"chestplate", EntityEquipmentSlot.CHEST, 8},
            {"leggings", EntityEquipmentSlot.LEGS, 7},
            {"boots", EntityEquipmentSlot.FEET, 4},
    };

    public static final List<Item> ALL_ITEMS = new ArrayList<>();

    static {
        for (Spec s : SPECS) {
            // ---- 锁链（R196 ItemChain：堆叠上限 8）----
            ALL_ITEMS.add(new ChainItem(s.name + "_chain"));

            // ---- 四件套 ----
            // R196 ItemArmor.getArmorTextureName 铁锁甲特判 "chainmail"（吃原版贴图），
            // 其余金属走 <material>_chainmail_layer_N；1.12.2 需自带 domain 才能落到 icpm 包。
            String armorTexture = "iron".equals(s.name) ? "chainmail" : "icpm:" + s.layerName;
            ItemArmor.ArmorMaterial material = EnumHelper.addArmorMaterial(
                    "icpm_" + s.name + "_chain", armorTexture, 1,
                    new int[]{s.protection, s.protection, s.protection, s.protection},
                    s.enchant, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 0.0F);

            for (Object[] p : PIECES) {
                String piece = (String) p[0];
                EntityEquipmentSlot slot = (EntityEquipmentSlot) p[1];
                int n = (Integer) p[2];
                ALL_ITEMS.add(new ChainArmor(
                        material, indexOf(slot), slot,
                        n * s.coef, s.protection, n,
                        s.name + "_chainmail_" + piece, armorTexture));
            }
        }
    }

    /** 1.12.2 的 renderIndex 仅为兼容保留（模型层按槽位选），沿用部件序号。 */
    private static int indexOf(EntityEquipmentSlot slot) {
        switch (slot) {
            case HEAD:
                return 0;
            case CHEST:
                return 1;
            case LEGS:
                return 2;
            default:
                return 3;
        }
    }

    private ICPMChainGear() {
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        for (Item i : ALL_ITEMS) {
            event.getRegistry().register(i);
        }
    }

    // ===================== 物品实现 =====================

    /** R196 {@code ItemChain}：{@code setMaxStackSize(8)}，材质件。 */
    static class ChainItem extends Item {
        ChainItem(String regName) {
            this.setMaxStackSize(8);
            this.setRegistryName("icpm:" + regName);
            this.setTranslationKey(regName);
            this.setCreativeTab(ICPM.CREATIVE_TAB);
        }
    }

    /** 锁甲一件：耐久与减伤按 R196 精确值覆写。 */
    public static class ChainArmor extends ItemArmor implements ICPMR196Armor {
        private final int r196MaxDamage;
        private final int r196Protection;
        private final int r196Components;
        private final String armorTexture;

        ChainArmor(ItemArmor.ArmorMaterial material, int renderIndex, EntityEquipmentSlot slot,
                   int maxDamage, int protection, int components, String regName,
                   String armorTexture) {
            super(material, renderIndex, slot);
            this.r196MaxDamage = maxDamage;
            this.r196Protection = protection;
            this.r196Components = components;
            this.armorTexture = armorTexture;
            this.setRegistryName("icpm:" + regName);
            this.setTranslationKey(regName);
            this.setCreativeTab(ICPM.CREATIVE_TAB);
        }

        /**
         * 供运行期探针核对贴图域。不能直接调 {@code getArmorMaterial().getName()}：
         * dev 环境里 {@code ItemArmor$ArmorMaterial.getName()} 是 SRG 名，实测会抛
         * {@code NoSuchMethodError}（[CHAINGEAR] 首轮自检踩过）。
         */
        public String r196ArmorTexture() {
            return armorTexture;
        }

        @Override
        public int getMaxDamage() {
            return r196MaxDamage;
        }

        @Override
        public int r196MaterialProtection() {
            return r196Protection;
        }

        @Override
        public int r196NumComponents() {
            return r196Components;
        }
    }
}
