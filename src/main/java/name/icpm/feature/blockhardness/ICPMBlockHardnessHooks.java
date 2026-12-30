package name.icpm.feature.blockhardness;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 地基机制③（忠实移植）：方块硬度真值替换。
 * 经 {@link name.icpm.transformer.asm.MethodHook} 注入 {@code Block.getBlockHardness(IBlockState, World, BlockPos)}
 * 的 RETURN，是 1.12.2 端 1.20.1 端 {@code ICPMBlockHardnessMixin} 的等价物，但<b>不依赖 MixinBooter</b>。
 *
 * <p>判决源：{@link ICPMBlockHardness#get(World, BlockPos, IBlockState)} 返回 R196 真值硬度；
 * 无 R196 覆盖时返回 {@code -1f} → 回退原版字段值。
 */
public final class ICPMBlockHardnessHooks {

    private ICPMBlockHardnessHooks() {
    }

    /**
     * RETURN_MODIFY 钩子：{@code original} = 原版方块硬度；
     * {@code block/state/world/pos} = 上下文。
     */
    public static float onGetBlockHardness(Block block, float original, IBlockState state, World world, BlockPos pos) {
        float r196 = ICPMBlockHardness.get(world, pos, state);
        return r196 >= 0.0F ? r196 : original;
    }
}
