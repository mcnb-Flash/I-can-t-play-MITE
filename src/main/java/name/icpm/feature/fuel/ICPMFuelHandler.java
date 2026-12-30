package name.icpm.feature.fuel;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * ICPM 炉燃料（R196 逐物品 {@code Item.getBurnTime} 忠实移植）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <ul>
 *   <li>{@code ItemBlock.java:167} —— <b>材料为木的方块</b> 1600（R196 判的是 material，不是名单）；</li>
 *   <li>{@code ItemCoal.java:48} —— 煤 / 木炭 1600；</li>
 *   <li>{@code ItemBucket.java:255} —— 岩浆桶 3200；</li>
 *   <li>{@code ItemBoat.java:90} —— 船 1200；</li>
 *   <li>{@code ItemBowl.java:121} —— 空木碗 200；</li>
 *   <li>{@code ItemTool.java:277} —— 木制工具 200、含木部件的工具 100。</li>
 * </ul>
 * {@code Item.java:1453} 另有两档 25/100，物品上下文未核，暂不纳入（见 PENDING_NOTE，不臆测）。
 *
 * <p>1.20.1 端以 mixin 覆写 {@code AbstractFurnaceBlockEntity.getBurnDuration}；1.12.2 改用 Forge
 * 事件 {@link FurnaceFuelBurnTimeEvent}（事件订阅类必须用**实例方法**——1.12.2 的 EventBus
 * 不派发 static @SubscribeEvent）。
 */
public class ICPMFuelHandler {

    /** Item.java:1453 那两档（25/100）的具体物品待核，未纳入前不得臆测 */
    public static final String PENDING_NOTE = "R196 Item.java:1453 的 25/100 两档物品上下文待核";

    /** R196 ItemTool.java:277：木制工具 */
    private static final int WOOD_TOOL = 200;

    @SubscribeEvent
    public void onFuelBurnTime(FurnaceFuelBurnTimeEvent event) {
        if (event == null) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (stack == null || stack.isEmpty()) {
            return;
        }
        int mite = burnTime(stack);
        if (mite > 0) {
            event.setBurnTime(mite);
        }
    }

    /** R196 燃烧时间（0 = 不是 R196 燃料，交回原版） */
    public static int burnTime(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }
        Item item = stack.getItem();
        if (item == null) {
            return 0;
        }
        // ItemBlock.java:167 —— 材料为木的方块 1600（材质判定，覆盖所有木种）
        if (item instanceof ItemBlock) {
            Block block = ((ItemBlock) item).getBlock();
            if (block != null && block.getMaterial(block.getDefaultState()) == Material.WOOD) {
                return 1600;
            }
        }
        // ItemCoal.java:48 —— 煤 / 木炭 1600
        if (item == Items.COAL) {
            return 1600;
        }
        // ItemBucket.java:255 —— 岩浆桶 3200
        if (item == Items.LAVA_BUCKET) {
            return 3200;
        }
        // ItemBoat.java:90 —— 船 1200
        if (item == Items.BOAT) {
            return 1200;
        }
        // ItemBowl.java:121 —— 空木碗 200
        if (item == Items.BOWL) {
            return 200;
        }
        // ItemTool.java:277 —— 木制工具 200
        if (item == Items.WOODEN_SWORD || item == Items.WOODEN_SHOVEL || item == Items.WOODEN_PICKAXE
                || item == Items.WOODEN_AXE || item == Items.WOODEN_HOE) {
            return WOOD_TOOL;
        }
        // Item.java:1457 —— 肥料 100（这就是原本 PENDING_NOTE 里那两档中的一档）
        if (item == name.icpm.feature.items.ICPMItems.MANURE) {
            return 100;
        }
        return 0;
    }

    /** 自检用：按注册名查表 */
    public static int burnTime(String registryName) {
        if (registryName == null) {
            return 0;
        }
        Item item = Item.getByNameOrId(registryName);
        return item == null ? 0 : burnTime(new ItemStack(item));
    }
}
