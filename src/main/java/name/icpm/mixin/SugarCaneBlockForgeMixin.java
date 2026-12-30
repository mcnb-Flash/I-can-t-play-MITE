package name.icpm.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 甘蔗生长 —— R196 BlockReed.updateTick 忠实移植。
 *
 * <pre>
 *   1) 成功率 = 0.2 × clamp(biomeTemperature - 0.2, 0, 1)
 *   2) 光照 15（白天露天约等于满亮度）
 *   3) 上方为空气、整株高度 < 3
 *   4) AGE+1；满 15 → 上方新长一节并本节约 0
 * </pre>
 *
 * 1.20.1 适配：randomTick(BlockState, ServerLevel, BlockPos, RandomSource) 在 BlockBehaviour；
 * getBiome(BlockPos) 经 BiomeManager 返回 Holder<Biome>；getMaxLocalRawBrightness 为接口默认方法。
 */
@Mixin(SugarCaneBlock.class)
public class SugarCaneBlockForgeMixin {

    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void icpm$randomTickR196(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        // 1) 温度概率
        float t = level.getBiome(pos).value().getBaseTemperature();
        float growthChance = 0.2f * Math.max(0.0f, Math.min(1.0f, t - 0.2f));
        if (growthChance <= 0.0f || random.nextFloat() >= growthChance) {
            ci.cancel();
            return;
        }
        // 2) 光照 15（白天露天约等于满亮度）
        if (level.getMaxLocalRawBrightness(pos.above()) < 15) {
            ci.cancel();
            return;
        }
        // 3) 上方为空气、整株高度 < 3
        if (!level.isEmptyBlock(pos.above())) {
            ci.cancel();
            return;
        }
        int height = 1;
        while (level.getBlockState(pos.below(height)).is(Blocks.SUGAR_CANE)) {
            ++height;
        }
        if (height >= 3) {
            ci.cancel();
            return;
        }
        // 4) AGE+1；满 15 → 上方新长一节，本节约 0
        int age = state.getValue(SugarCaneBlock.AGE);
        if (age == 15) {
            level.setBlockAndUpdate(pos.above(), Blocks.SUGAR_CANE.defaultBlockState());
            level.setBlock(pos, state.setValue(SugarCaneBlock.AGE, 0), 2);
        } else {
            level.setBlock(pos, state.setValue(SugarCaneBlock.AGE, age + 1), 2);
        }
        ci.cancel();
    }
}
