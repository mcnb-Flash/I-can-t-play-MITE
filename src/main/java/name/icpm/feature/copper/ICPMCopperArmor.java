package name.icpm.feature.copper;

import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;

import name.icpm.ICPM;

/**
 * 铜护甲注册（1.12.2 端）：R196 的铜「板甲」与「锁甲」两套，共 8 件。
 *
 * <p>判决源（{@code Item.java:389-440}、{@code ItemArmor.java}）：
 * <ul>
 *   <li>板甲：{@code helmetCopper/plateCopper/legsCopper/bootsCopper}，
 *       {@code new ItemHelmet(id, Material.copper, false)} 等，贴图 {@code armor/copper_*}，
 *       护甲层 {@code copper_layer_1/2.png}；</li>
 *   <li>锁甲：{@code helmetChainCopper/plateChainCopper/legsChainCopper/bootsChainCopper}，
 *       构造参数 {@code is_chain_mail=true}，贴图 {@code armor/copper_chainmail_*}；</li>
 *   <li>减伤：{@code getMaterialProtection()} 铜 7，锁甲 −2 → 板甲 7/件、锁甲 5/件；</li>
 *   <li>耐久：{@code getMultipliedDurability() = N × Material.copper.durability 4.0}，
 *       非锁甲再 ×2；N = 头盔 5 / 胸甲 8 / 护腿 7 / 靴 4 →
 *       板甲 40/64/56/32、锁甲 20/32/28/16；</li>
 *   <li>附魔性 30（{@code EnumEquipmentMaterial.copper}）。</li>
 * </ul>
 *
 * <p>贴图/模型已由 {@code tools/gen_copper_plate_assets.py} 从 E 盘 MITE 1.6.4 原版材质包同步
 * （{@code textures/items/copper_{helmet,chestplate,leggings,boots}.png} + 模型 + 语言）；
 * 护甲层 {@code copper_layer_1/2.png} 与 {@code copper_chainmail_layer_1/2.png} 在
 * {@code textures/models/armor/}。
 */
public final class ICPMCopperArmor {

    // ---- 锁甲（R196 is_chain_mail = true）----
    public static final ItemArmor HELMET = new CopperArmor(ICPMCopperMaterial.COPPER_ARMOR, 0,
            EntityEquipmentSlot.HEAD, ICPMCopperMaterial.DUR_HELMET, 5, "copper_chainmail_helmet", "icpm:copper_chainmail");
    public static final ItemArmor CHESTPLATE = new CopperArmor(ICPMCopperMaterial.COPPER_ARMOR, 1,
            EntityEquipmentSlot.CHEST, ICPMCopperMaterial.DUR_CHEST, 5, "copper_chainmail_chestplate", "icpm:copper_chainmail");
    public static final ItemArmor LEGGINGS = new CopperArmor(ICPMCopperMaterial.COPPER_ARMOR, 2,
            EntityEquipmentSlot.LEGS, ICPMCopperMaterial.DUR_LEGS, 5, "copper_chainmail_leggings", "icpm:copper_chainmail");
    public static final ItemArmor BOOTS = new CopperArmor(ICPMCopperMaterial.COPPER_ARMOR, 3,
            EntityEquipmentSlot.FEET, ICPMCopperMaterial.DUR_BOOTS, 5, "copper_chainmail_boots", "icpm:copper_chainmail");

    // ---- 板甲（R196 is_chain_mail = false）----
    public static final ItemArmor PLATE_HELMET = new CopperArmor(ICPMCopperMaterial.COPPER_PLATE_ARMOR, 0,
            EntityEquipmentSlot.HEAD, ICPMCopperMaterial.DUR_PLATE_HELMET, 7, "copper_helmet", "icpm:copper");
    public static final ItemArmor PLATE_CHESTPLATE = new CopperArmor(ICPMCopperMaterial.COPPER_PLATE_ARMOR, 1,
            EntityEquipmentSlot.CHEST, ICPMCopperMaterial.DUR_PLATE_CHEST, 7, "copper_chestplate", "icpm:copper");
    public static final ItemArmor PLATE_LEGGINGS = new CopperArmor(ICPMCopperMaterial.COPPER_PLATE_ARMOR, 2,
            EntityEquipmentSlot.LEGS, ICPMCopperMaterial.DUR_PLATE_LEGS, 7, "copper_leggings", "icpm:copper");
    public static final ItemArmor PLATE_BOOTS = new CopperArmor(ICPMCopperMaterial.COPPER_PLATE_ARMOR, 3,
            EntityEquipmentSlot.FEET, ICPMCopperMaterial.DUR_PLATE_BOOTS, 7, "copper_boots", "icpm:copper");

    private ICPMCopperArmor() {
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册全部铜护甲（锁甲 4 + 板甲 4）。 */
    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void register(net.minecraftforge.event.RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(
                HELMET, CHESTPLATE, LEGGINGS, BOOTS,
                PLATE_HELMET, PLATE_CHESTPLATE, PLATE_LEGGINGS, PLATE_BOOTS);
    }

    /** 铜护甲一件：耐久、减伤与贴图名按 R196 精确值覆写。 */
    public static class CopperArmor extends ItemArmor implements name.icpm.feature.armor.ICPMR196Armor {
        private final int r196MaxDamage;
        private final int r196Protection;
        private final String armorTexture;

        CopperArmor(ItemArmor.ArmorMaterial material, int renderIndex, EntityEquipmentSlot slot,
                    int maxDamage, int protection, String regName, String armorTexture) {
            super(material, renderIndex, slot);
            this.r196MaxDamage = maxDamage;
            this.r196Protection = protection;
            this.armorTexture = armorTexture;
            setRegistryName("icpm:" + regName);
            setTranslationKey(regName);
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        /** 供运行期探针核对贴图域（dev 不能调 ArmorMaterial.getName()，SRG 名）。 */
        public String r196ArmorTexture() {
            return armorTexture;
        }

        @Override
        public int getMaxDamage() {
            return r196MaxDamage;
        }

        /** R196 {@code ItemArmor.getMaterialProtection()}：铜 7，锁甲 −2 → 5。 */
        @Override
        public int r196MaterialProtection() {
            return r196Protection;
        }

        /** R196 {@code getNumComponentsForDurability()}：头盔 5 / 胸甲 8 / 护腿 7 / 靴子 4。 */
        @Override
        public int r196NumComponents() {
            switch (this.armorType) {
                case HEAD:
                    return 5;
                case CHEST:
                    return 8;
                case LEGS:
                    return 7;
                default:
                    return 4;
            }
        }
    }
}
