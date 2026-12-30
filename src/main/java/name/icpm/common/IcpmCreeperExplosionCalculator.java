package name.icpm.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.block.state.BlockState;

/**
 * MITE 忠实移植：爬行者爆炸使用两个独立半径。
 *
 * <p>R196 中爬行者爆炸：方块破坏半径 = explosionRadius × 0.715，实体伤害半径 = explosionRadius × 1.1。
 * 1.20.1 的爆炸只有单一 radius，因此这里：
 *  - 调用方传入 实体半径 = 基础半径 × 1.1（作为爆炸的 radius），保证实体伤害范围符合 R196；
 *  - 方块破坏在 {@link #shouldBlockExplode} 中按 0.715/1.1 的比例裁剪上限，使方块破坏半径 = 基础 × 0.715。
 *
 * <p>1.20.1 适配：直接继承 ExplosionDamageCalculator，其默认实现即为标准 MOB 爆炸行为，与 R196 一致。
 * 由 Kotlin 版本迁移而来（原 class 继承 ExplosionDamageCalculator）。
 */
public class IcpmCreeperExplosionCalculator extends ExplosionDamageCalculator {

    // 方块半径相对爆炸 radius（=基础×1.1）的比例 = 0.715 / 1.1
    private static final float BLOCK_RADIUS_FACTOR = 0.715f / 1.1f;

    @Override
    public boolean shouldBlockExplode(Explosion explosion, BlockGetter level, BlockPos pos,
                                      BlockState blockState, float radius) {
        if (!super.shouldBlockExplode(explosion, level, pos, blockState, radius)) {
            return false;
        }
        float limit = radius * BLOCK_RADIUS_FACTOR;
        return pos.getCenter().distanceToSqr(explosion.getPosition()) <= limit * limit;
    }
}
