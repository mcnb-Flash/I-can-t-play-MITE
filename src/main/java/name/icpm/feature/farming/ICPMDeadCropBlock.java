package name.icpm.feature.farming;

import net.minecraft.block.BlockCrops;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.Random;

/**
 * R196 枯死作物方块（BlockCropsDead 忠实移植）。
 *
 * <p>触发（由 {@code ICPMPlantDiseaseMixin} 驱动，对应 R196 BlockCrops.updateTick）：
 * <ul>
 *   <li>旱死：耕地干燥且 5%/随机刻 —— 未成熟转本方块（保留生长进度）；成熟的直接掉落收获物变空气；</li>
 *   <li>疫病致死：染病作物 1/64/随机刻 —— 转本方块（成熟的进度 -1，未成熟保持）。</li>
 * </ul>
 *
 * <p>忠实行为（对应 R196 BlockCropsDead.java）：
 * <ul>
 *   <li>setTickRandomly(false)：无随机刻（不会复活/生长）；</li>
 *   <li>canUseBonemeal=false：骨粉无效（R196 fertilize=false）；</li>
 *   <li>getItemDropped=Items.AIR / quantityDropped=0：破坏无任何掉落；</li>
 *   <li>仅保留生长进度（AGE 0-7）用于视觉阶段（dead/0-6 贴图，源自 MITE RP）。</li>
 * </ul>
 */
public class ICPMDeadCropBlock extends BlockCrops {

    /** 由构造器回填（RegistryEvent 注册时实例化） */
    public static ICPMDeadCropBlock INSTANCE;

    public ICPMDeadCropBlock() {
        super();
        // R196: setTickRandomly(false) —— 枯死作物不再参与随机刻
        this.setTickRandomly(false);
        this.setRegistryName("icpm:dead_crop");
        this.setTranslationKey("dead_crop");
        INSTANCE = this;
    }

    /** R196 BlockCropsDead.fertilize = false：骨粉无效 */
    @Override
    public boolean canUseBonemeal(World world, Random rand, BlockPos pos, IBlockState state) {
        return false;
    }

    /** R196 BlockCropsDead.dropBlockAsEntityItem = 0：无掉落 */
    @Override
    public Item getItemDropped(IBlockState state, Random rand, int fortune) {
        return Items.AIR;
    }

    @Override
    public int quantityDropped(IBlockState state, int fortune, Random rand) {
        return 0;
    }

    /** 供 Mixin 按生长进度放置：AGE 0-7 → 视觉阶段 0-6（R196 枯死作物 7 个阶段贴图） */
    public static int stageOf(int age) {
        return Math.min(age, 6);
    }

    /** 供 Mixin 转死时构造目标状态（保留 R196 生长进度） */
    public static IBlockState placeState(int age) {
        return INSTANCE.getDefaultState().withProperty(AGE, Math.max(0, Math.min(7, age)));
    }
}
