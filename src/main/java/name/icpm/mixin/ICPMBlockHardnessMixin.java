package name.icpm.mixin;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import name.icpm.feature.blockhardness.ICPMBlockHardness;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 将方块基础硬度替换为 R196 真值（地基机制③）。
 * 结构参考主树 ICPMBlockHardness 的「分类 + 精选表 + 原版回退」，数值用 R196 Block.java 字面量/常量真值。
 *
 * <p><b>为什么用 @Inject(RETURN) 而不是 @Overwrite + @Shadow</b>（2026-11-05 生产崩溃后重做）：
 * <ul>
 *   <li>{@code blockHardness} 是 protected 字段、{@code getBlockHardness} 是 public 方法，
 *       按 {@code MixinPreProcessorStandard} 的规则，<b>非 private 目标不允许用 aliases</b>
 *       （实测报 {@code Non-private field cannot be aliased}）；</li>
 *   <li>{@code @Shadow}/{@code @Overwrite} 的成员查找走 RemapperChain 而非 refmap，
 *       生产环境（SRG 名）下 MCP 名恒等映射查不到目标，必崩；</li>
 *   <li>RETURN 注入拿到的返回值就是原方法的 {@code return this.blockHardness;}，
 *       等价于原字段值，R196 无覆盖时直接放行，行为与整体覆写一致。</li>
 * </ul>
 */
@Mixin(Block.class)
public abstract class ICPMBlockHardnessMixin {

    @Inject(method = "getBlockHardness(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/world/World;Lnet/minecraft/util/math/BlockPos;)F",
            at = @At("RETURN"), cancellable = true)
    private void icpm$r196Hardness(IBlockState blockState, World worldIn, BlockPos pos,
                                   CallbackInfoReturnable<Float> cir) {
        float r196 = ICPMBlockHardness.get(worldIn, pos, blockState);
        if (r196 >= 0.0f) {
            cir.setReturnValue(r196);
        }
    }
}
