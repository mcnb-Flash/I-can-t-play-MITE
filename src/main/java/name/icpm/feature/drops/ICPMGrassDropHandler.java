package name.icpm.feature.drops;

import net.minecraft.block.Block;
import net.minecraft.block.BlockDeadBush;
import net.minecraft.block.BlockTallGrass;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.List;

/**
 * ICPM 草类/枯灌木掉落（R196 忠实移植）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile）：
 * <pre>
 * // BlockTallGrass.dropBlockAsEntityItem
 * if (info.wasSelfDropped() || info.wasNotLegal()) return super.dropBlockAsEntityItem(info);
 * if (!info.wasHarvestedByPlayer() || this.getItemSubtype(info.getMetadata()) != 1) return 0;
 * return this.dropBlockAsEntityItem(info, Item.seeds.itemID, 0, 1, 0.2f);
 *
 * // BlockDeadBush.dropBlockAsEntityItem
 * if (this.isWitherwood(info.getMetadata())) { ... chance_of_stick = 0.5f; }
 * else { ... chance_of_stick = 0.05f; }
 * return this.dropBlockAsEntityItem(info, Item.stick.itemID, 0, 1, chance_of_stick);
 * </pre>
 *
 * <p><b>R196 规则要点</b>：
 * <ol>
 *   <li><b>高草</b>（1.6.4 的 BlockTallGrass metadata=1，即 1.12.2 的 EnumType.GRASS）：
 *       玩家采集时 <b>20%</b> 掉 1 个小麦种子；</li>
 *   <li><b>非玩家采集</b>（爆炸/活塞等）→ <b>0 掉落</b>；</li>
 *   <li><b>蕨类 / 枯萎蕨</b>（metadata=2 / 0）→ <b>0 掉落</b>；</li>
 *   <li><b>枯灌木</b>（BlockDeadBush）：普通 <b>5%</b> 掉 1 个木棍
 *       （R196 的 witherwood 变体 50%，1.12.2 无此变体 → 记为平台取舍）；</li>
 *   <li>草方块（BlockGrass）在 R196 只掉泥土，<b>不掉种子</b>。</li>
 * </ol>
 *
 * <p><b>1.12.2 平台差异与实现口径</b>：
 * <ul>
 *   <li>1.12.2 原生 {@code BlockTallGrass.getDrops} 是 <b>1/8</b> 概率掉种子，
 *       且高草与蕨类都掉 → 与 R196 不符，故先移除原生种子再按 R196 重掷；</li>
 *   <li>1.6.4 的 {@code dropBlockAsEntityItem} 在 1.12.2 无对应物，改用 Forge 的
 *       {@link BlockEvent.HarvestDropsEvent}（由 {@code Block.harvestBlock} /
 *       {@code Block.dropBlockAsItemWithChance} 触发）；</li>
 *   <li>该事件的 {@code getPlayer()} 正好区分采集者：玩家路径由
 *       {@code Block.harvesters} ThreadLocal 传入玩家，非玩家路径为 null
 *       → 精确对应 R196 的 {@code wasHarvestedByPlayer()} 条件。</li>
 * </ul>
 */
public final class ICPMGrassDropHandler {

    /** R196：高草掉小麦种子的概率 */
    public static final float SEED_CHANCE = 0.2F;

    /** R196：枯灌木掉木棍的概率（witherwood 变体为 0.5，1.12.2 无此变体） */
    public static final float STICK_CHANCE = 0.05F;

    private ICPMGrassDropHandler() {
    }

    @SubscribeEvent
    public static void onHarvestDrops(BlockEvent.HarvestDropsEvent event) {
        if (event == null) {
            return;
        }
        IBlockState state = event.getState();
        if (state == null) {
            return;
        }
        Block block = state.getBlock();
        List<ItemStack> drops = event.getDrops();
        if (drops == null) {
            return;
        }
        World world = event.getWorld();

        if (block instanceof BlockTallGrass) {
            // 移除 1.12.2 原生的 1/8 概率种子（高草与蕨都掉，与 R196 不符）
            removeItem(drops, net.minecraft.init.Items.WHEAT_SEEDS);
            // R196：非玩家采集 → 0 掉落
            // 1.12.2 的 HarvestDropsEvent 取采集者是 getHarvester()（非 getPlayer()）
            if (event.getHarvester() == null) {
                return;
            }
            // R196：仅高草（metadata=1 / EnumType.GRASS）掉种子，蕨类与枯萎蕨不掉
            if (state.getValue(BlockTallGrass.TYPE) != BlockTallGrass.EnumType.GRASS) {
                return;
            }
            if (world != null && world.rand.nextFloat() < SEED_CHANCE) {
                drops.add(new ItemStack(net.minecraft.init.Items.WHEAT_SEEDS));
            }
            return;
        }

        if (block instanceof BlockDeadBush) {
            // R196：枯灌木 5% 掉 1 木棍（玩家/非玩家采集都掉，R196 此规则无玩家条件）
            if (world != null && world.rand.nextFloat() < STICK_CHANCE) {
                drops.add(new ItemStack(net.minecraft.init.Items.STICK));
            }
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

    /** 供自检使用：给定状态是否为「玩家采集可得种子」的高草 */
    public static boolean isSeedGrass(IBlockState state) {
        return state != null
                && state.getBlock() instanceof BlockTallGrass
                && state.getValue(BlockTallGrass.TYPE) == BlockTallGrass.EnumType.GRASS;
    }
}
