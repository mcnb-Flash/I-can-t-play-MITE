package name.icpm.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 摔落缓冲 —— R196（sky 实测）：
 * 摔落在玻璃/雪块等易碎方块上时最大只受 5 点伤害，且该方块会被砸碎。
 * 1.20.1（javap 核实）：LivingEntity.calculateFallDamage(float, float) -> int。
 * 1.20.1 的 Level.destroyBlock 为 4 参 (BlockPos, boolean, Entity, int)，
 * 末参 int 用 512（抑制相邻方块连锁更新）。
 */
@Mixin(LivingEntity.class)
public class FragileLandingForgeMixin {

    private static final int FALL_CAP_ON_FRAGILE = 5;

    private static boolean isFragile(Block block) {
        return block == Blocks.GLASS
                || block == Blocks.GLASS_PANE
                || block == Blocks.WHITE_STAINED_GLASS
                || block == Blocks.SNOW_BLOCK;
    }

    @Inject(method = "calculateFallDamage", at = @At("RETURN"), cancellable = true, require = 1)
    private void icpm$capFallOnFragile(float distance, float damageMultiplier, CallbackInfoReturnable<Integer> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        Level level = self.level();
        BlockPos foot = self.blockPosition();
        BlockState below = level.getBlockState(foot.below());
        if (!isFragile(below.getBlock())) {
            return;
        }
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            // 方块被砸碎（不产生掉落）
            serverLevel.destroyBlock(foot.below(), false, self, 512);
        }
        int damage = cir.getReturnValueI();
        if (damage > FALL_CAP_ON_FRAGILE) {
            cir.setReturnValue(FALL_CAP_ON_FRAGILE);
        }
    }
}
