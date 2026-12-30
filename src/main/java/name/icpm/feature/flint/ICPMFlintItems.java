package name.icpm.feature.flint;

import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemFishingRod;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemSword;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;
import name.icpm.feature.arrow.ICPMArrows;

/**
 * 燧石系物品注册（1.12.2 端）：燧石岩 / 燧石片 / 燧石锹 / 燧石短斧 / 燧石斧 / 燧石小刀 / 燧石箭 / 燧石钓竿。
 *
 * <p>R196 判决源（1.6.4-MITE decompile）：
 * <ul>
 *   <li>{@code Item.flint} = ItemRock（maxStackSize 16，MITE 改写的砾石掉落产物）；</li>
 *   <li>{@code Item.chipFlint} = ItemShard（1 燧石岩 → 4 燧石片，RecipesIngots）；</li>
 *   <li>{@code shovelFlint/hatchetFlint/axeFlint} = ItemSpade/ItemHatchet/ItemAxe（Material.flint）；</li>
 *   <li>{@code knifeFlint} = ItemKnife（Material.flint）；</li>
 *   <li>{@code arrowFlint} = ItemArrow（Material.flint，craftingDifficulty 40）；</li>
 *   <li>{@code fishingRodFlint} = ItemFishingRod（Material.flint）。</li>
 * </ul>
 *
 * <p>1.12.2 平台映射口径：原版无 ItemHatchet/ItemKnife，故燧石短斧→ItemAxe、燧石小刀→ItemSword（记为平台取舍，非跳过）。
 * 各工具 {@code getMaxDamage()} 覆盖为 R196 精确耐久（见 {@link ICPMFlintMaterial}）。
 */
public final class ICPMFlintItems {

    /** 燧石岩（R196 ItemRock，maxStack 16）。 */
    public static final Item FLINT_ROCK = new Item()
            .setRegistryName("icpm:flint_rock")
            .setTranslationKey("flint_rock")
            .setMaxStackSize(16)
            .setCreativeTab(ICPM.CREATIVE_TAB);

    /** 燧石片（R196 ItemShard，1 岩→4 片）。 */
    public static final Item FLINT_CHIP = new Item()
            .setRegistryName("icpm:flint_chip")
            .setTranslationKey("flint_chip")
            .setCreativeTab(ICPM.CREATIVE_TAB);

    public static final Item SPADE = new FlintSpade();
    public static final Item AXE = new FlintAxe();
    public static final Item HATCHET = new FlintHatchet();
    public static final Item KNIFE = new FlintKnife();
    /** 燧石箭（icpm:flint_arrow）已升级为 R196 十种箭体系的 0 号物品，注册见 ICPMArrows。 */
    public static final Item ARROW = ICPMArrows.FLINT;
    public static final Item FISHING_ROD = new FlintFishingRod();

    private ICPMFlintItems() {
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册全部燧石系物品（燧石箭由 ICPMArrows 统一注册）。 */
    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(
                FLINT_ROCK, FLINT_CHIP, SPADE, AXE, HATCHET, KNIFE, FISHING_ROD);
    }

    static class FlintSpade extends ItemSpade {
        FlintSpade() {
            super(ICPMFlintMaterial.FLINT_TOOL);
            setRegistryName("icpm:flint_shovel");
            setTranslationKey("flint_shovel");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMFlintMaterial.DUR_SHOVEL;
        }
    }

    static class FlintAxe extends ItemAxe {
        FlintAxe() {
            super(ICPMFlintMaterial.FLINT_TOOL, 3.0F, -3.0F);
            setRegistryName("icpm:flint_axe");
            setTranslationKey("flint_axe");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMFlintMaterial.DUR_AXE;
        }
    }

    static class FlintHatchet extends ItemAxe {
        FlintHatchet() {
            super(ICPMFlintMaterial.FLINT_TOOL, 2.0F, -2.8F);
            setRegistryName("icpm:flint_hatchet");
            setTranslationKey("flint_hatchet");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMFlintMaterial.DUR_AXE;
        }
    }

    static class FlintKnife extends ItemSword {
        FlintKnife() {
            super(ICPMFlintMaterial.FLINT_TOOL);
            setRegistryName("icpm:flint_knife");
            setTranslationKey("flint_knife");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMFlintMaterial.DUR_KNIFE;
        }
    }

    static class FlintFishingRod extends ItemFishingRod {
        FlintFishingRod() {
            setRegistryName("icpm:flint_fishing_rod");
            setTranslationKey("flint_fishing_rod");
            setCreativeTab(ICPM.CREATIVE_TAB);
        }

        @Override
        public int getMaxDamage() {
            return ICPMFlintMaterial.DUR_FISHING_ROD;
        }
    }
}
