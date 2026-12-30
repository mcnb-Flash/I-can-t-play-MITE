package name.icpm.feature.copper;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

/**
 * 铜方块注册（1.12.2 端）：铜矿石 {@code icpm:copper_ore} 与铜块 {@code icpm:copper_block}。
 *
 * <p>R196 数值：铜矿石/铜块均为金属方块（Material.copper 为金属、min_harvest_level=2），
 * 故挖掘等级设为 2（对应铁镐及以上），由铜镐及以上开采。铜块为存储块（9 铜锭合成）。
 *
 * <p>注：1.12.2 的 {@code Block.setHarvestLevel(String,int)} 返回 void，不能与其它 setter 链式，
 * 故此处用静态初始化块逐句赋值。
 *
 * <p>两方块均注册 ItemBlock（玩家可获取/放置）。模型/贴图已由 sync_textures_164.py 从
 * E 盘 MITE 1.6.4 原版材质包同步（textures/blocks/copper_ore.png、copper_block.png）。
 */
public final class ICPMCopperBlocks {

    public static final Block COPPER_ORE;
    public static final Block COPPER_BLOCK;

    static {
        COPPER_ORE = new Block(Material.ROCK);
        COPPER_ORE.setHardness(3.0f);
        COPPER_ORE.setResistance(5.0f);
        COPPER_ORE.setHarvestLevel("pickaxe", 2);
        COPPER_ORE.setRegistryName("icpm", "copper_ore");
        COPPER_ORE.setTranslationKey("copper_ore");
        COPPER_ORE.setCreativeTab(ICPM.CREATIVE_TAB);

        COPPER_BLOCK = new Block(Material.IRON);
        COPPER_BLOCK.setHardness(3.0f);
        COPPER_BLOCK.setResistance(6.0f);
        // R196 BlockOreStorage = 金属材质 min_harvest_level + 1：copper(2)+1 = 3
        COPPER_BLOCK.setHarvestLevel("pickaxe", 3);
        COPPER_BLOCK.setRegistryName("icpm", "copper_block");
        COPPER_BLOCK.setTranslationKey("copper_block");
        COPPER_BLOCK.setCreativeTab(ICPM.CREATIVE_TAB);
    }

    private ICPMCopperBlocks() {
    }

    /** 订阅 RegistryEvent.Register&lt;Block&gt; 注册铜方块。 */
    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().registerAll(COPPER_ORE, COPPER_BLOCK);
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册对应的 ItemBlock。 */
    @SubscribeEvent
    public static void registerItemBlocks(RegistryEvent.Register<Item> event) {
        ItemBlock ibOre = new ItemBlock(COPPER_ORE);
        ibOre.setRegistryName("icpm", "copper_ore");
        ItemBlock ibBlock = new ItemBlock(COPPER_BLOCK);
        ibBlock.setRegistryName("icpm", "copper_block");
        event.getRegistry().registerAll(ibOre, ibBlock);
    }

    /** 自检用：按注册名查方块是否已注册。 */
    public static boolean isRegistered() {
        return Block.REGISTRY.getObject(new ResourceLocation("icpm", "copper_ore")) == COPPER_ORE
                && Block.REGISTRY.getObject(new ResourceLocation("icpm", "copper_block")) == COPPER_BLOCK;
    }
}
