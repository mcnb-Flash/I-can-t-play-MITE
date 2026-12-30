package name.icpm.mixin;

import java.util.Random;

import net.minecraft.block.BlockStaticLiquid;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.mob.elemental.ICPMFireElementalSpawn;

/**
 * R196 火元素生成入口（{@code BlockStationary.java:43-66}）。
 *
 * <p>R196 把这段写在 {@code BlockStationary.updateTick} 的 {@code blockMaterial == lava}
 * 分支最前面，之后才继续原版的岩浆扩散逻辑。1.12.2 的对应方法是
 * {@code BlockStaticLiquid.updateTick}（静止液体），故注入 HEAD 且<b>不取消</b>，
 * 让原版扩散照常执行。
 */
@Mixin(BlockStaticLiquid.class)
public abstract class ICPMLavaSpawnMixin {

    @Inject(method = "updateTick", at = @At("HEAD"))
    private void icpm$spawnFireElemental(World world, BlockPos pos, IBlockState state,
                                         Random rand, CallbackInfo ci) {
        ICPMFireElementalSpawn.trySpawn(world, pos, rand);
    }
}
