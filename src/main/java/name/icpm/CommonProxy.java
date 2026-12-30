package name.icpm;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;

import name.icpm.feature.copper.ICPMCopperBlocks;
import name.icpm.feature.copper.ICPMCopperItems;
import name.icpm.feature.items.ICPMItems;
import name.icpm.feature.throwable.ICPMThrowables;
import name.icpm.feature.underworld.ICPMMiteOreBlocks;

/**
 * ICPM 公共/服务端代理（@SidedProxy 的 serverSide）。
 * 服务端不需要任何客户端专属初始化（渲染/本地化），故此处仅保留公共初始化；
 * 客户端专属逻辑放 {@link name.icpm.client.ICPMClientProxy}。
 */
public class CommonProxy {

    public void init(FMLInitializationEvent event) {
        registerFurnaceRecipes();
    }

    /**
     * 客户端模型相关订阅者注册（服务端空实现）。
     *
     * <p>必须在 {@code preInit} 调用：{@link net.minecraftforge.client.event.ModelRegistryEvent}
     * 在 preInit 之后、init 之前派发，晚于 init 再注册就收不到事件了。
     */
    public void registerClientModels() {
    }

    /**
     * R196 矿石→锭 熔炼配方。
     *
     * <p>1.12.2 不支持 JSON 熔炼（json 写 {@code minecraft:smelting}/{@code forge:smelting} 会被 FML 拒绝，
     * 报 "Unknown recipe type"），故在此用代码注册。必须在物品/方块注册完成后
     * （{@code FMLInitializationEvent}）执行，此时 ItemBlock 与锭物品均已入注册表。
     *
     * <p>{@link FurnaceRecipes#addSmelting} 按输入 Item 去重（HashMap 覆盖同键），客户端/服务端各注册一次幂等。
     */
    private void registerFurnaceRecipes() {
        addSmelt(ICPMMiteOreBlocks.SILVER_ORE, ICPMItems.SILVER_INGOT, 0.7f);
        addSmelt(ICPMMiteOreBlocks.MITHRIL_ORE, ICPMItems.MITHRIL_INGOT, 0.7f);
        addSmelt(ICPMMiteOreBlocks.ADAMANTIUM_ORE, ICPMItems.ADAMANTIUM_INGOT, 0.7f);
        addSmelt(ICPMCopperBlocks.COPPER_ORE, ICPMCopperItems.COPPER_INGOT, 0.7f);

        // R196 RecipesMITE.java:154/158：黏土球 → 砖、下界岩 → 下界砖（产出换成 MITE 的可投掷物品）。
        // 1.12.2 原版这两条（→ minecraft:brick / minecraft:netherbrick）先移除，再按原经验值注册新条目。
        removeSmelt(Items.CLAY_BALL);
        removeSmelt(Item.getItemFromBlock(net.minecraft.init.Blocks.NETHERRACK));
        addSmelt(Items.CLAY_BALL, ICPMThrowables.BRICK, 0.3F, "clay_ball");
        addSmelt(Item.getItemFromBlock(net.minecraft.init.Blocks.NETHERRACK),
                ICPMThrowables.NETHER_BRICK, 0.1F, "netherrack");
    }

    private void addSmelt(net.minecraft.block.Block ore, Item ingot, float xp) {
        Item oreItem = Item.getItemFromBlock(ore);
        if (oreItem != Items.AIR && ingot != Items.AIR) {
            FurnaceRecipes.instance().addSmelting(oreItem, new ItemStack(ingot), xp);
            ICPM.LOGGER.info("[ICPM] 注册熔炼配方 {} -> {}", oreItem.getRegistryName(), ingot.getRegistryName());
        } else {
            ICPM.LOGGER.warn("[ICPM] 跳过熔炼：矿石物品或锭缺失 {} / {}",
                    ore.getRegistryName(), ingot.getRegistryName());
        }
    }

    /** 单条熔炼（输入为物品，非方块矿石）。 */
    private void addSmelt(Item input, Item output, float xp, String label) {
        if (input != null && output != null && input != Items.AIR && output != Items.AIR) {
            FurnaceRecipes.instance().addSmelting(input, new ItemStack(output), xp);
            ICPM.LOGGER.info("[ICPM] 注册熔炼配方 {} -> {}", label, output.getRegistryName());
        } else {
            ICPM.LOGGER.warn("[ICPM] 跳过熔炼：输入或产出缺失 {}", label);
        }
    }

    /**
     * 移除 1.12.2 原版按物品键注册的熔炼条目（{@code addSmelting(Item,...)} 以
     * {@code new ItemStack(item, 1, 32767)} 作键，通配 metadata）。
     */
    private void removeSmelt(Item input) {
        if (input == null || input == Items.AIR) {
            return;
        }
        java.util.Iterator<java.util.Map.Entry<ItemStack, ItemStack>> it =
                FurnaceRecipes.instance().getSmeltingList().entrySet().iterator();
        int removed = 0;
        while (it.hasNext()) {
            ItemStack key = it.next().getKey();
            if (!key.isEmpty() && key.getItem() == input) {
                it.remove();
                removed++;
            }
        }
        if (removed > 0) {
            ICPM.LOGGER.info("[ICPM] 已移除原版熔炼条目 {}（{} 条）", input.getRegistryName(), removed);
        }
    }
}
