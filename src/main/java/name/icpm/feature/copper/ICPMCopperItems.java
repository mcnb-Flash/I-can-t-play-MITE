package name.icpm.feature.copper;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

/**
 * 铜金属物品注册（1.12.2 端）：铜锭 / 铜粒 / 铜币。
 *
 * <p>贴图/模型已由 sync_textures_164.py 从 E 盘 MITE 1.6.4 原版材质包同步
 * （textures/items/copper_ingot.png、copper_nugget.png、copper_coin.png）。
 *
 * <p>注：原 {@code ICPMItems} 中仅含 COPPER_COIN，现统一收拢到本类，避免重复注册。
 */
public final class ICPMCopperItems {

    public static final Item COPPER_INGOT = mat("copper_ingot");
    public static final Item COPPER_NUGGET = mat("copper_nugget");
    public static final Item COPPER_COIN = mat("copper_coin");
    /** 铜链（R196 Item.chainCopper）：5 粒合成，锁甲套的材料。 */
    public static final Item COPPER_CHAIN = mat("copper_chain");

    private ICPMCopperItems() {
    }

    /** 简易材料物品：注册名 = 翻译键 = 文件名，堆叠 64，进 ICPM 创造分页。 */
    private static Item mat(String name) {
        return new Item()
                .setRegistryName("icpm:" + name)
                .setTranslationKey(name)
                .setMaxStackSize(64)
                .setCreativeTab(ICPM.CREATIVE_TAB);
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册全部铜金属物品。 */
    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(COPPER_INGOT, COPPER_NUGGET, COPPER_COIN, COPPER_CHAIN);
    }

    /** 自检用：按注册名查物品是否已注册。 */
    public static boolean isRegistered() {
        return Item.REGISTRY.getObject(new ResourceLocation("icpm", "copper_ingot")) == COPPER_INGOT
                && Item.REGISTRY.getObject(new ResourceLocation("icpm", "copper_coin")) == COPPER_COIN;
    }
}
