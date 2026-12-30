package name.icpm.feature.metals;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemSword;
import net.minecraft.util.ResourceLocation;
import net.minecraft.init.SoundEvents;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MITE 进阶金属注册（1.12.2 端）：锈铁 / 银 / 古金属 / 秘银 / 艾德曼。
 *
 * <p>判决源：{@code E:/MITE R196空壳/.../src_deobf/net/minecraft/src/}
 * <ul>
 *   <li>EnumEquipmentMaterial：rusted_iron(耐久系数4.0, 附魔0, poor)、silver(4.0, 30)、
 *       ancient_metal(16.0, 40)、mithril(64.0, 100)、adamantium(256.0, 40)；</li>
 *   <li>Material.java:646 rusted_iron = new Material(EnumEquipmentMaterial.rusted_iron)
 *       .setMetal(true).setRequiresTool().setMinHarvestLevel(2) → 工具有效等级=2（金属取原值）；</li>
 *   <li>ToolMaterialHarvestEfficiency / Material.getDamageVsEntity：
 *       rusted_iron(材质min2, eff1.25, dmg2.0)、silver(材质min2, 1.75, 3.0)、
 *       ancient_metal(材质min3, 2.0, 4.0)、mithril(材质min4, 2.5, 5.0)、adamantium(材质min5, 3.0, 6.0)；</li>
 *   <li>工具 harvestLevel = R196 工具有效等级（非金属取(值-1)、金属取原值）：
 *       rusted_iron=2、silver=2、ancient_metal=3、mithril=3、adamantium=4（非裸材质值 4/5）。</li>
 *   <li>ItemTool.getMultipliedDurability = 4.0(base) × N × material.durability × 100
 *       = 400 × N × 系数（N 见各工具类 getNumComponentsForDurability：
 *       sword2 / pickaxe3 / axe3 / shovel1 / hoe2 / dagger1 / knife1 / hatchet1 /
 *       mattock4 / scythe2 / battle_axe4 / war_hammer5 / shears2）；</li>
 *   <li>ItemArmor.getMaterialProtection（常规）：rusted_iron6 / silver7 / ancient_metal8 /
 *       mithril9 / adamantium10（锁甲减 2）；</li>
 *   <li>ItemArmor.getMultipliedDurability = N × 材质系数，非锁甲再 ×2
 *       → 常规护甲耐久 = N × 系数 × 2（N：头盔5/胸甲8/腿甲7/靴4）。</li>
 *   <li>存储块：R196 Block.java 仅有 blockSilver/blockMithril/blockAdamantium/blockAncientMetal，
 *       无 blockRustedIron，故锈铁无存储块（hasBlock=false）。</li>
 * </ul>
 *
 * <p>与铜端一致：工具/护甲均用 {@code getMaxDamage()} 覆盖为精确 R196 值（材料默认耐久被忽略）。
 * 斧类用双参构造绕过 ItemAxe 单参构造里按 ordinal 索引硬编码数组的越界问题（同铜端做法）。
 *
 * <p>古金属无主世界矿（仅地下世界产出），故不生成矿石冶炼配方（ore 配方保持缺失，与 R196 一致）。
 * 锈铁在 R196 亦无锭/粒/币/块，故只生成物品模型、无合成配方（见 gen_metal_assets.py 口径）。
 */
public final class ICPMAdvancedMetals {

    // ===================== R196 数值表（按金属集中，便于审计）=====================
    private static final class Spec {
        final String name;          // registry/texture 前缀：silver / ancient_metal / mithril / adamantium
        final int harvestLevel;     // 工具挖掘等级
        final float efficiency;     // 工具效率
        final float damage;         // 工具伤害加成
        final int toolEnchant;      // 工具附魔性
        final int armorProt;        // 常规护甲减伤/件
        final int armorEnchant;     // 护甲附魔性
        final float coef;           // 耐久系数（工具=400*N*coef，护甲=N*coef*2）
        final boolean hasBlock;      // 是否生成存储块（R196 无 blockRustedIron）

        Spec(String name, int harvestLevel, float efficiency, float damage,
             int toolEnchant, int armorProt, int armorEnchant, float coef, boolean hasBlock) {
            this.name = name;
            this.harvestLevel = harvestLevel;
            this.efficiency = efficiency;
            this.damage = damage;
            this.toolEnchant = toolEnchant;
            this.armorProt = armorProt;
            this.armorEnchant = armorEnchant;
            this.coef = coef;
            this.hasBlock = hasBlock;
        }
    }

    // harvestLevel = 工具有效等级（R196 ItemTool.getMaterialHarvestLevel：非金属取(值-1)、金属取原值）。
    //   银(金属,min2→2)、古金属(金属,min3→3)、秘银(非金属,min4→3)、艾德曼(非金属,min5→4)。
    //   锈铁(金属,min2→2) 见 R196 Material.java:646 setMetal(true).setMinHarvestLevel(2)。
    // hasBlock：R196 Block.java 仅有 blockSilver(205)/blockMithril/blockAdamantium/blockAncientMetal，
    //   **无 blockRustedIron**，故锈铁不生成存储块。
    private static final Spec[] SPECS = new Spec[]{
            // 锈铁：R196 EnumEquipmentMaterial.rusted_iron(耐久系数4.0, 附魔0, poor)
            //   + ItemTool.getMaterialHarvestEfficiency=1.25 / Material.getDamageVsEntity=2.0
            //   + ItemArmor.getMaterialProtection=6 / Material.setMinHarvestLevel(2, 金属取原值→harvestLevel=2)
            //   + 附魔性0。骨王(R196 EntityBoneLord)专属装备材质，故纳入金属系统统一生成。
            new Spec("rusted_iron", 2, 1.25f, 2.0f, 0, 6, 0, 4.0f, false),
            new Spec("silver", 2, 1.75f, 3.0f, 30, 7, 30, 4.0f, true),
            new Spec("ancient_metal", 3, 2.0f, 4.0f, 40, 8, 40, 16.0f, true),
            new Spec("mithril", 3, 2.5f, 5.0f, 100, 9, 100, 64.0f, true),
            new Spec("adamantium", 4, 3.0f, 6.0f, 40, 10, 40, 256.0f, true),
    };

    /** 工具定义：[后缀, 基类, N, 攻击伤害(仅斧用), 攻击速度(仅斧用)]。 */
    // N = R196 各工具类 getNumComponentsForDurability()：
    //   sword2 / pickaxe3 / axe3 / shovel1 / hoe2 / dagger1 / knife1(继承 ItemDagger) /
    //   hatchet1 / mattock4 / scythe2 / battle_axe4 / war_hammer5 / shears2
    private static final Object[][] TOOL_DEFS = {
            {"sword", "sword", 2, 0f, 0f},
            {"pickaxe", "pickaxe", 3, 0f, 0f},
            {"axe", "axe", 3, 7.0f, -3.0f},
            {"shovel", "shovel", 1, 0f, 0f},
            {"hoe", "hoe", 2, 0f, 0f},
            {"dagger", "sword", 1, 0f, 0f},
            {"knife", "sword", 1, 0f, 0f},
            {"hatchet", "axe", 1, 6.0f, -2.8f},
            {"mattock", "pickaxe", 4, 0f, 0f},
            {"scythe", "hoe", 2, 0f, 0f},
            {"battle_axe", "axe", 4, 8.0f, -3.2f},
            {"war_hammer", "axe", 5, 9.0f, -3.4f},
            {"shears", "shears", 2, 0f, 0f},
    };

    /** 护甲件：[后缀, 渲染索引, 槽位, N(耐久系数乘子)]。 */
    // N = R196 ItemHelmet5 / ItemCuirass8 / ItemLeggings7 / ItemBoots4。
    private static final Object[][] ARMOR_DEFS = {
            {"helmet", 0, EntityEquipmentSlot.HEAD, 5},
            {"chestplate", 1, EntityEquipmentSlot.CHEST, 8},
            {"leggings", 2, EntityEquipmentSlot.LEGS, 7},
            {"boots", 3, EntityEquipmentSlot.FEET, 4},
    };

    // ===================== 运行时实例容器 =====================
    public static final List<Item> ALL_ITEMS = new ArrayList<>();
    public static final List<Block> ALL_BLOCKS = new ArrayList<>();

    static {
        for (Spec s : SPECS) {
            Item.ToolMaterial tm = EnumHelper.addToolMaterial(
                    "icpm_" + s.name, s.harvestLevel, (int) (s.coef * 100f),
                    s.efficiency, s.damage, s.toolEnchant);
            // 贴图在 assets/icpm/textures/models/armor/<metal>_layer_N.png，
            // 1.12.2 需显式写 domain，否则回退 minecraft 域（javap -c LayerArmorBase 实证）。
            ItemArmor.ArmorMaterial am = EnumHelper.addArmorMaterial(
                    "icpm_" + s.name, "icpm:" + s.name, 1,
                    new int[]{s.armorProt, s.armorProt, s.armorProt, s.armorProt},
                    s.armorEnchant, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0.0f);

            // ---- 工具 ----
            for (Object[] td : TOOL_DEFS) {
                String suffix = (String) td[0];
                int n = (Integer) td[2];
                int dur = (int) (400 * n * s.coef);
                String reg = s.name + "_" + suffix;
                Item tool;
                switch ((String) td[1]) {
                    case "sword":
                        tool = new GItemSword(tm, reg, dur);
                        break;
                    case "pickaxe":
                        tool = new GItemPickaxe(tm, reg, dur);
                        break;
                    case "axe":
                        tool = new GItemAxe(tm, reg, dur, (Float) td[3], (Float) td[4]);
                        break;
                    case "shovel":
                        tool = new GItemSpade(tm, reg, dur);
                        break;
                    case "hoe":
                        tool = new GItemHoe(tm, reg, dur);
                        break;
                    case "shears":
                        tool = new GItemShears(reg, dur);
                        break;
                    default:
                        throw new IllegalStateException("未知工具基类: " + td[1]);
                }
                ALL_ITEMS.add(tool);
            }

            // ---- 护甲（常规金属，对应 {name}_layer_1/2.png）----
            // R196 ItemArmor.getMultipliedDurability()：
            //   durability = N × material.durability; if (!is_chain_mail) durability *= 2.0f;
            // 本端只实现「常规(非锁甲)」护甲 → 故乘 2。
            for (Object[] ad : ARMOR_DEFS) {
                String suffix = (String) ad[0];
                int n = (Integer) ad[3];
                int dur = (int) (n * s.coef * 2.0f);
                String reg = s.name + "_" + suffix;
                ALL_ITEMS.add(new GItemArmor(am, (Integer) ad[1], (EntityEquipmentSlot) ad[2], dur,
                        s.armorProt, n, reg));
            }

            // ---- 存储块 + ItemBlock ----
            // 注意：挖掘门槛统一由 ICPMMiningLevels.applyMiteHarvestLevels 按 R196 值设置
            // （存储块 = 金属材质 min_harvest_level + 1），此处不预设 harvestLevel。
            // R196 无 blockRustedIron（Block.java 只有 blockSilver/blockMithril/blockAdamantium/
            // blockAncientMetal），故锈铁不生成存储块（hasBlock=false）。
            if (s.hasBlock) {
                Block block = new Block(Material.ROCK);
                block.setHardness(5.0f);
                block.setResistance(10.0f);
                block.setRegistryName("icpm", s.name + "_block");
                block.setTranslationKey(s.name + "_block");
                block.setCreativeTab(ICPM.CREATIVE_TAB);
                ItemBlock ib = new ItemBlock(block);
                ib.setRegistryName(block.getRegistryName());
                ib.setCreativeTab(ICPM.CREATIVE_TAB);
                ALL_BLOCKS.add(block);
                ALL_ITEMS.add(ib);
            }
        }
    }

    private ICPMAdvancedMetals() {
    }

    // ===================== 注册接线 =====================

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        for (Block b : ALL_BLOCKS) {
            event.getRegistry().register(b);
        }
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        for (Item i : ALL_ITEMS) {
            event.getRegistry().register(i);
        }
    }

    // ===================== 通用子类（注入 R196 精确耐久）=====================

    private static void init(Item item, String reg) {
        item.setRegistryName("icpm:" + reg);
        item.setTranslationKey(reg);
        item.setCreativeTab(ICPM.CREATIVE_TAB);
    }

    static class GItemSword extends ItemSword {
        private final int dur;

        GItemSword(Item.ToolMaterial m, String reg, int dur) {
            super(m);
            init(this, reg);
            this.dur = dur;
        }

        @Override
        public int getMaxDamage() {
            return dur;
        }
    }

    static class GItemPickaxe extends ItemPickaxe {
        private final int dur;

        GItemPickaxe(Item.ToolMaterial m, String reg, int dur) {
            super(m);
            init(this, reg);
            this.dur = dur;
        }

        @Override
        public int getMaxDamage() {
            return dur;
        }
    }

    static class GItemAxe extends ItemAxe {
        private final int dur;

        GItemAxe(Item.ToolMaterial m, String reg, int dur, float atkDmg, float atkSpd) {
            super(m, atkDmg, atkSpd);
            init(this, reg);
            this.dur = dur;
        }

        @Override
        public int getMaxDamage() {
            return dur;
        }
    }

    static class GItemSpade extends ItemSpade {
        private final int dur;

        GItemSpade(Item.ToolMaterial m, String reg, int dur) {
            super(m);
            init(this, reg);
            this.dur = dur;
        }

        @Override
        public int getMaxDamage() {
            return dur;
        }
    }

    static class GItemHoe extends ItemHoe {
        private final int dur;

        GItemHoe(Item.ToolMaterial m, String reg, int dur) {
            super(m);
            init(this, reg);
            this.dur = dur;
        }

        @Override
        public int getMaxDamage() {
            return dur;
        }
    }

    static class GItemShears extends ItemShears {
        private final int dur;

        GItemShears(String reg, int dur) {
            super();
            init(this, reg);
            this.dur = dur;
        }

        @Override
        public int getMaxDamage() {
            return dur;
        }
    }

    static class GItemArmor extends ItemArmor implements name.icpm.feature.armor.ICPMR196Armor {
        private final int dur;
        private final int r196Protection;
        private final int r196Components;

        GItemArmor(ItemArmor.ArmorMaterial mat, int idx, EntityEquipmentSlot slot, int dur,
                   int protection, int components, String reg) {
            super(mat, idx, slot);
            init(this, reg);
            this.dur = dur;
            this.r196Protection = protection;
            this.r196Components = components;
        }

        @Override
        public int getMaxDamage() {
            return dur;
        }

        /** R196 {@code ItemArmor.getMaterialProtection()}（板甲，未扣锁甲的 2）。 */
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
