package name.icpm.feature.copper;

import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemSword;

import name.icpm.ICPM;

/**
 * 铜工具注册（1.12.2 端）。1.12.2 的 MC 无原生铜工具，故全部自建。
 *
 * <p>全部使用 {@link ICPMCopperMaterial#COPPER_TOOL}（R196 铜工具材料：挖掘等级 2、效率 1.75、伤害加成 3.0、附魔 30）。
 * 各工具 {@code getMaxDamage()} 覆盖为 R196 精确耐久（见 {@link ICPMCopperMaterial} 注释中的 N 推导）。
 *
 * <p>核心 5 种（剑/镐/斧/锹/锄）+ MITE 扩展 8 种（匕首/战斧/战锤/短斧/耙/镰/小刀/剪刀）。
 * 扩展工具的 R196 专属行为（战锤击退、匕首潜行加成等）待逐类移植，本批次先以「铜材料 + 正确贴图」落地可用工具。
 *
 * <p>贴图/模型已由 sync_textures_164.py 从 E 盘 MITE 1.6.4 原版材质包同步（textures/items/copper_*.png 及各 item 模型）。
 */
public final class ICPMCopperTools {

    public static final ItemSword SWORD = new CopperSword();
    public static final ItemPickaxe PICKAXE = new CopperPickaxe();
    public static final ItemAxe AXE = new CopperAxe();
    public static final ItemSpade SHOVEL = new CopperShovel();
    public static final ItemHoe HOE = new CopperHoe();

    public static final ItemSword DAGGER = new CopperDagger();
    public static final ItemAxe BATTLE_AXE = new CopperBattleAxe();
    public static final ItemAxe WAR_HAMMER = new CopperWarHammer();
    public static final ItemAxe HATCHET = new CopperHatchet();
    public static final ItemPickaxe MATTOCK = new CopperMattock();
    public static final ItemHoe SCYTHE = new CopperScythe();
    public static final ItemSword KNIFE = new CopperKnife();
    public static final ItemShears SHEARS = new CopperShears();

    private ICPMCopperTools() {
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册全部铜工具。 */
    @net.minecraftforge.fml.common.eventhandler.SubscribeEvent
    public static void register(net.minecraftforge.event.RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(
                SWORD, PICKAXE, AXE, SHOVEL, HOE,
                DAGGER, BATTLE_AXE, WAR_HAMMER, HATCHET, MATTOCK, SCYTHE, KNIFE, SHEARS);
    }

    // ===================== 各铜工具子类 =====================

    static class CopperSword extends ItemSword {
        CopperSword() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_sword");
            setTranslationKey("copper_sword");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_SWORD;
        }
    }

    static class CopperPickaxe extends ItemPickaxe {
        CopperPickaxe() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_pickaxe");
            setTranslationKey("copper_pickaxe");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_PICKAXE;
        }
    }

    static class CopperAxe extends ItemAxe {
        CopperAxe() {
            // 双参构造：避开 ItemAxe 单参构造里按 material.ordinal() 索引硬编码长度 5 的
            // ATTACK_DAMAGES/ATTACK_SPEEDS 数组（COPPER_TOOL 动态追加到枚举末尾，ordinal 远超 5 会越界）
            super(ICPMCopperMaterial.COPPER_TOOL, 7.0F, -3.0F);
            setRegistryName("icpm:copper_axe");
            setTranslationKey("copper_axe");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_AXE;
        }
    }

    static class CopperShovel extends ItemSpade {
        CopperShovel() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_shovel");
            setTranslationKey("copper_shovel");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_SHOVEL;
        }
    }

    static class CopperHoe extends ItemHoe {
        CopperHoe() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_hoe");
            setTranslationKey("copper_hoe");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_HOE;
        }
    }

    static class CopperDagger extends ItemSword {
        CopperDagger() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_dagger");
            setTranslationKey("copper_dagger");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_SWORD;
        }
    }

    static class CopperBattleAxe extends ItemAxe {
        CopperBattleAxe() {
            super(ICPMCopperMaterial.COPPER_TOOL, 8.0F, -3.2F);
            setRegistryName("icpm:copper_battle_axe");
            setTranslationKey("copper_battle_axe");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_AXE;
        }
    }

    static class CopperWarHammer extends ItemAxe {
        CopperWarHammer() {
            super(ICPMCopperMaterial.COPPER_TOOL, 9.0F, -3.4F);
            setRegistryName("icpm:copper_war_hammer");
            setTranslationKey("copper_war_hammer");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_AXE;
        }
    }

    static class CopperHatchet extends ItemAxe {
        CopperHatchet() {
            super(ICPMCopperMaterial.COPPER_TOOL, 6.0F, -2.8F);
            setRegistryName("icpm:copper_hatchet");
            setTranslationKey("copper_hatchet");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_AXE;
        }
    }

    static class CopperMattock extends ItemPickaxe {
        CopperMattock() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_mattock");
            setTranslationKey("copper_mattock");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_PICKAXE;
        }
    }

    static class CopperScythe extends ItemHoe {
        CopperScythe() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_scythe");
            setTranslationKey("copper_scythe");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_HOE;
        }
    }

    static class CopperKnife extends ItemSword {
        CopperKnife() {
            super(ICPMCopperMaterial.COPPER_TOOL);
            setRegistryName("icpm:copper_knife");
            setTranslationKey("copper_knife");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_SWORD;
        }
    }

    static class CopperShears extends ItemShears {
        CopperShears() {
            super();
            setRegistryName("icpm:copper_shears");
            setTranslationKey("copper_shears");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMCopperMaterial.DUR_SHOVEL;
        }
    }
}
