package name.icpm.feature.farming;

import java.util.Random;

import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.NonNullList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * R196 {@code BlockOnion}（{@code BlockOnion.java:11-38}）：5 个视觉阶段的洋葱作物。
 *
 * <p><b>阶段映射</b>：R196 用 8 个生长刻度（{@code growth} 0~7）映射到 5 张图：
 * <pre>
 *   growth: 0  1  2  3  4  5  6  7
 *   stage : 0  1  1  2  2  3  3  4
 * </pre>
 * 1.12.2 的 {@code BlockCrops} 恰好也是 8 个 {@code AGE}(0~7)，所以 {@code AGE} 直接当 growth 用，
 * 视觉映射交给 {@code blockstates/onions.json}（age 1/2 共用 stage1 等）。这样不用改生长逻辑，
 * 也不会像自定义 property 那样和其它作物机制（病害 mixin 的 metadata 处理）打架。
 *
 * <p><b>掉落</b>（{@code BlockCrops.java:299-325} + {@code BlockOnion.java:30-33}）：
 * <ul>
 *   <li>{@code growth == 0}（刚种下）：掉 1 个种子（也就是洋葱本身）；</li>
 *   <li>成熟（{@code growth == 7}）：掉 {@code getMatureYield()} 个，四分之一的概率 3 个、否则 2 个；</li>
 *   <li>其它中间阶段：<b>什么都不掉</b>（R196 的 else 分支直接 return 0）。</li>
 * </ul>
 *
 * <p><b>未移植</b>：R196 的丰收附魔（{@code Enchantment.harvesting}）会给每个掉落单位
 * {@code 1 + 0.5×等级比例} 的概率再翻一个（{@code Block.java:1362-1367}）。
 * 1.12.2 的 {@code getDrops} 不传工具栈，拿不到附魔等级，这一条留待用
 * {@code BlockEvent.BreakEvent} 单独补（已在记忆里登记）。
 */
public class ICPMOnionBlock extends BlockCrops {

    /** R196 {@code BlockOnion.getMatureYield()}：{@code Math.random() < 0.25 ? 3 : 2}。 */
    private static final float THREE_ONION_CHANCE = 0.25F;

    public ICPMOnionBlock() {
        setRegistryName("icpm:onions");
        setTranslationKey("icpm.onions");
        setHardness(0.02F);
    }

    /** {@code BlockOnion.getSeedItem() = Item.onion}。 */
    @Override
    protected Item getSeed() {
        return name.icpm.feature.food.ICPMFoodItems.ONION;
    }

    /** {@code BlockOnion.getCropItem() = Item.onion}（种子与产物是同一样东西）。 */
    @Override
    protected Item getCrop() {
        return name.icpm.feature.food.ICPMFoodItems.ONION;
    }

    @Override
    public void getDrops(NonNullList<ItemStack> drops, IBlockAccess world, BlockPos pos,
                         IBlockState state, int fortune) {
        int age = getAge(state);
        if (age == 0) {
            drops.add(new ItemStack(getSeed()));
            return;
        }
        if (!isMaxAge(state)) {
            return; // R196：非成熟、非刚种下 → 不掉落
        }
        Random random = new Random();
        int quantity = random.nextFloat() < THREE_ONION_CHANCE ? 3 : 2;
        drops.add(new ItemStack(getCrop(), quantity));
    }
}
