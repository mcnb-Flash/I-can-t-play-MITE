package name.icpm.feature.underworld;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

/**
 * MITE 矿石方块（1.12.2 端）：银矿 / 秘银矿 / 艾德曼矿。
 *
 * <p>铜矿已在 {@link name.icpm.feature.copper.ICPMCopperBlocks} 中；本类补齐其余三种
 * MITE 专属矿石。贴图取自 E 盘 MITE 1.6.4 原版材质包
 * （textures/blocks/{silver,mithril,adamantium}_ore.png，由 sync_textures_164.py 同步）。
 *
 * <p>挖掘等级/硬度沿用 MITE 的矿石层次（移植参考 R196 工具/护甲 tiers）：
 *  - 银矿：铁镐及以上（harvestLevel 2）
 *  - 秘银矿：钻石镐及以上（harvestLevel 3）
 *  - 艾德曼矿：钻石镐及以上（harvestLevel 3）
 *
 * <p>注：1.12.2 的 {@code Block.setHarvestLevel(String,int)} 返回 void，故逐句赋值。
 */
public final class ICPMMiteOreBlocks {

    public static final Block SILVER_ORE;
    public static final Block MITHRIL_ORE;
    public static final Block ADAMANTIUM_ORE;

    static {
        SILVER_ORE = new Block(Material.ROCK);
        SILVER_ORE.setHardness(3.0f);
        SILVER_ORE.setResistance(5.0f);
        SILVER_ORE.setHarvestLevel("pickaxe", 2);
        SILVER_ORE.setRegistryName("icpm", "silver_ore");
        SILVER_ORE.setTranslationKey("silver_ore");
        SILVER_ORE.setCreativeTab(ICPM.CREATIVE_TAB);

        MITHRIL_ORE = new Block(Material.ROCK);
        MITHRIL_ORE.setHardness(3.0f);
        MITHRIL_ORE.setResistance(5.0f);
        MITHRIL_ORE.setHarvestLevel("pickaxe", 3);
        MITHRIL_ORE.setRegistryName("icpm", "mithril_ore");
        MITHRIL_ORE.setTranslationKey("mithril_ore");
        MITHRIL_ORE.setCreativeTab(ICPM.CREATIVE_TAB);

        ADAMANTIUM_ORE = new Block(Material.ROCK);
        ADAMANTIUM_ORE.setHardness(5.0f);
        ADAMANTIUM_ORE.setResistance(10.0f);
        ADAMANTIUM_ORE.setHarvestLevel("pickaxe", 3);
        ADAMANTIUM_ORE.setRegistryName("icpm", "adamantium_ore");
        ADAMANTIUM_ORE.setTranslationKey("adamantium_ore");
        ADAMANTIUM_ORE.setCreativeTab(ICPM.CREATIVE_TAB);
    }

    private ICPMMiteOreBlocks() {
    }

    /** 订阅 RegistryEvent.Register&lt;Block&gt; 注册三种 MITE 矿石方块。 */
    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(SILVER_ORE, MITHRIL_ORE, ADAMANTIUM_ORE);
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册对应 ItemBlock。 */
    @SubscribeEvent
    public static void registerItemBlocks(RegistryEvent.Register<Item> event) {
        for (Block b : new Block[]{SILVER_ORE, MITHRIL_ORE, ADAMANTIUM_ORE}) {
            ItemBlock ib = new ItemBlock(b);
            ib.setRegistryName(b.getRegistryName());
            ib.setCreativeTab(ICPM.CREATIVE_TAB);
            event.getRegistry().register(ib);
        }
    }
}
