package name.icpm.feature.glass;

import name.icpm.feature.items.ICPMItems;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.List;

/**
 * R196 玻璃掉落玻璃碎片（判决源 {@code BlockGlass.dropBlockAsEntityItem}：普通玻璃掉 6 碎片；
 * {@code BlockPane}：thinGlass 掉 1 碎片）。
 *
 * <p>染色玻璃 / 染色玻璃板 R196 不掉碎片 → 此处仅处理 {@link Blocks#GLASS} 与 {@link Blocks#GLASS_PANE}。
 *
 * <p>精准采集（silk touch）交回原版：原版对玻璃使用 silk 时掉落整块玻璃，本处理器在
 * {@code isSilkTouching()} 时直接放行（不向掉落列表追加碎片），故 silk 仍得整块。
 */
public class ICPMGlassShardHandler {

    /** 普通玻璃碎片数（R196 6）。 */
    public static final int GLASS_SHARD_COUNT = 6;
    /** 玻璃板碎片数（R196 1）。 */
    public static final int PANE_SHARD_COUNT = 1;

    /** 给定方块对应的碎片数；非玻璃类返回 0。 */
    public static int shardCount(Block block) {
        if (block == Blocks.GLASS) {
            return GLASS_SHARD_COUNT;
        }
        if (block == Blocks.GLASS_PANE) {
            return PANE_SHARD_COUNT;
        }
        return 0;
    }

    @SubscribeEvent
    public void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        Block block = event.getState().getBlock();
        int count = shardCount(block);
        if (count <= 0) {
            return;
        }
        // 精准采集：原版已掉落整块玻璃，不再追加碎片
        if (event.isSilkTouching()) {
            return;
        }
        List<ItemStack> drops = event.getDrops();
        drops.clear();
        drops.add(new ItemStack(ICPMItems.GLASS_SHARD, count));
        event.setDropChance(1.0f);
    }
}
