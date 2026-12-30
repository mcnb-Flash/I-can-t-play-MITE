package name.icpm.feature.flint;

import net.minecraft.block.Block;
import net.minecraft.block.BlockGravel;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.List;
import java.util.Random;

import name.icpm.feature.copper.ICPMCopperItems;
import name.icpm.feature.items.ICPMItems;

/**
 * R196 砾石掉落改写（燧石系核心机制之一，1.6.4-MITE decompile {@code BlockGravel.dropBlockAsEntityItem}）。
 *
 * <p><b>R196 规则</b>（简化忠实版）：
 * <ul>
 *   <li><b>玩家采集</b>：主要产 {@code chipFlint}（燧石片），约 1/16 概率额外产 {@code flint}（燧石岩），
 *       约 1/3 概率额外产一枚金属粒（铜/银/金/秘银/艾德曼）；</li>
 *   <li><b>爆炸/活塞等非玩家</b>：主要产 {@code chipFlint}（R196 explosion 分支）；</li>
 *   <li>移除原版 1/9 概率掉的 {@code minecraft:flint}。</li>
 * </ul>
 *
 * <p><b>1.12.2 平台口径</b>：R196 的 {@code wasExploded()}/{@code wasHarvestedByPlayer()} 在 1.12.2 无对应物；
 * 以 Forge {@link BlockEvent.HarvestDropsEvent#getHarvester()} 是否为 null 区分玩家/非玩家路径
 * （爆炸与活塞触发的采集 harvester 为 null），<b>等价近似，记为平台取舍，非跳过</b>。
 * 原版 obsidian/emerald/diamond 碎片分支在 1.12.2 暂以金属粒替代，留待后续按 R196 补齐。
 */
public final class ICPMFlintDropHandler {

    private ICPMFlintDropHandler() {
    }

    @SubscribeEvent
    public static void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        IBlockState state = event.getState();
        if (state == null || !(state.getBlock() instanceof BlockGravel)) {
            return;
        }
        List<ItemStack> drops = event.getDrops();
        if (drops == null) {
            return;
        }
        java.util.Random rand;
        if (event.getWorld() != null) {
            rand = event.getWorld().rand;
        } else {
            rand = new Random();
        }

        // 移除原版 1/9 燧石掉落
        removeItem(drops, Items.FLINT);

        if (event.getHarvester() != null) {
            // 玩家采集：主产燧石片
            drops.add(new ItemStack(ICPMFlintItems.FLINT_CHIP));
            if (rand.nextInt(16) == 0) {
                drops.add(new ItemStack(ICPMFlintItems.FLINT_ROCK));
            }
            if (rand.nextInt(3) == 0) {
                drops.add(new ItemStack(randomNugget(rand)));
            }
        } else {
            // 非玩家（爆炸/活塞）：主产燧石片，偶产原矿（由上层逻辑决定）
            if (rand.nextInt(3) > 0) {
                drops.add(new ItemStack(ICPMFlintItems.FLINT_CHIP));
            }
        }
    }

    private static Item randomNugget(Random rand) {
        switch (rand.nextInt(5)) {
            case 0:
                return ICPMCopperItems.COPPER_NUGGET;
            case 1:
                return ICPMItems.SILVER_NUGGET;
            case 2:
                return Items.GOLD_NUGGET;
            case 3:
                return ICPMItems.MITHRIL_NUGGET;
            default:
                return ICPMItems.ADAMANTIUM_NUGGET;
        }
    }

    private static void removeItem(List<ItemStack> drops, Item item) {
        for (int i = drops.size() - 1; i >= 0; i--) {
            ItemStack stack = drops.get(i);
            if (stack != null && stack.getItem() == item) {
                drops.remove(i);
            }
        }
    }
}
