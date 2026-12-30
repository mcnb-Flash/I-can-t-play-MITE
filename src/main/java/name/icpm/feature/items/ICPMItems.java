package name.icpm.feature.items;

import net.minecraft.item.Item;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import name.icpm.ICPM;

/**
 * ICPM 自定义物品注册（1.12.2 端）。
 *
 * <p>1.12.2 已移除 {@code GameRegistry.register(Item)}，物品须走
 * {@link RegistryEvent.Register} 事件注册；故本类以静态 {@code @SubscribeEvent} 订阅该事件，
 * 由 mod 构造器把本类注册到 Forge 事件总线。
 *
 * <p>R196/MITE 真实材质来自项目根 {@code ICPM-MITE1.6.4-RP}（已复制进
 * {@code assets/icpm/textures/items/}），不再使用占位图。物品统一归入
 * {@link ICPM#CREATIVE_TAB} 创造分页。
 */
public final class ICPMItems {

    /** 玻璃碎片（R196 Item.shardGlass）：玻璃破坏掉 6、玻璃板掉 1。 */
    public static final Item GLASS_SHARD = mat("glass_shard");

    /** 肌腱（R196 Item.sinew）：1 皮革 -> 4，燧石/黑曜石工具与刀的绑扎件。 */
    public static final Item SINEW = mat("sinew");

    /** 肥料（R196 ItemManure）：给耕地打施肥标记、让蘑菇分阶段长大。 */
    public static final Item MANURE = new name.icpm.feature.livestock.ICPMItemManure()
            .setRegistryName("icpm:manure")
            .setTranslationKey("manure")
            .setMaxStackSize(64)
            .setCreativeTab(ICPM.CREATIVE_TAB);

    // —— MITE 金属体系（锭 / 粒 / 币），材质取自 R196 1.6.4 ——
    // 注：铜锭/粒/币已迁移至 feature.copper.ICPMCopperItems，避免重复注册。
    public static final Item SILVER_INGOT = mat("silver_ingot");
    public static final Item SILVER_NUGGET = mat("silver_nugget");
    public static final Item SILVER_COIN = mat("silver_coin");
    public static final Item ANCIENT_METAL_INGOT = mat("ancient_metal_ingot");
    public static final Item ANCIENT_METAL_NUGGET = mat("ancient_metal_nugget");
    public static final Item ANCIENT_METAL_COIN = mat("ancient_metal_coin");
    public static final Item MITHRIL_INGOT = mat("mithril_ingot");
    public static final Item MITHRIL_NUGGET = mat("mithril_nugget");
    public static final Item MITHRIL_COIN = mat("mithril_coin");
    public static final Item ADAMANTIUM_INGOT = mat("adamantium_ingot");
    public static final Item ADAMANTIUM_NUGGET = mat("adamantium_nugget");
    public static final Item ADAMANTIUM_COIN = mat("adamantium_coin");
    public static final Item GOLD_COIN = mat("gold_coin");

    // —— MITE 宝石碎片（合成/附魔材料）——
    public static final Item DIAMOND_SHARD = mat("diamond_shard");
    public static final Item EMERALD_SHARD = mat("emerald_shard");
    public static final Item OBSIDIAN_SHARD = mat("obsidian_shard");
    public static final Item QUARTZ_SHARD = mat("quartz_shard");

    /** R196 {@code Item.bowAncientMetal}：长死者 / 守卫的默认武器，耐久 64。 */
    public static final Item ANCIENT_METAL_BOW =
            new name.icpm.feature.underworld.ItemAncientMetalBow()
                    .setRegistryName("icpm:ancient_metal_bow")
                    .setTranslationKey("ancient_metal_bow")
                    .setCreativeTab(ICPM.CREATIVE_TAB);

    /** R196 {@code Item.bowMithril}（{@code Item.java:378}）：耐久 128，箭速 +25%。 */
    public static final Item MITHRIL_BOW =
            new name.icpm.feature.arrow.ItemMithrilBow()
                    .setRegistryName("icpm:bow_mithril")
                    .setTranslationKey("bow_mithril")
                    .setCreativeTab(ICPM.CREATIVE_TAB);

    private ICPMItems() {
    }

    /** 简易 MITE 材料物品：注册名 = 翻译键 = 文件名，堆叠 64，进 ICPM 创造分页。 */
    private static Item mat(String name) {
        return new Item()
                .setRegistryName("icpm:" + name)
                .setTranslationKey(name)
                .setMaxStackSize(64)
                .setCreativeTab(ICPM.CREATIVE_TAB);
    }

    /** 订阅 RegistryEvent.Register&lt;Item&gt; 注册全部 ICPM 物品。 */
    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        event.getRegistry().registerAll(
                GLASS_SHARD,
                SINEW,
                MANURE,
                SILVER_INGOT, SILVER_NUGGET, SILVER_COIN,
                ANCIENT_METAL_INGOT, ANCIENT_METAL_NUGGET, ANCIENT_METAL_COIN,
                MITHRIL_INGOT, MITHRIL_NUGGET, MITHRIL_COIN,
                ADAMANTIUM_INGOT, ADAMANTIUM_NUGGET, ADAMANTIUM_COIN,
                GOLD_COIN,
                DIAMOND_SHARD, EMERALD_SHARD, OBSIDIAN_SHARD, QUARTZ_SHARD,
                ANCIENT_METAL_BOW, MITHRIL_BOW);
    }

    /** 自检用：按注册名查物品是否已注册。 */
    public static boolean isRegistered() {
        ResourceLocation rl = new ResourceLocation("icpm", "glass_shard");
        return Item.REGISTRY.getObject(rl) == GLASS_SHARD;
    }
}
