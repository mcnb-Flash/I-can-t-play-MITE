package name.icpm.mixin;

import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldServer;

import name.icpm.feature.spawn.ICPMSpawnerAnimals;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 接管原版怪物 / 和平生物生成调度，改用 R196 的算法。
 *
 * <p><b>R196 判决源</b>：{@code SpawnerAnimals.performRandomLivingEntitySpawning}（{@code :404-437}）
 * —— 每 tick 不再无条件扫描区块，而是深层 0.1 / 地表 0.17 的概率闸门 + 生成率修正系数，
 * 且和平生物降到每 400 tick 一次。</p>
 *
 * <p><b>平台差异</b>：{@code spawnOnSetTickRate == true} 表示新载入区块的首次补种，
 * R196 对应 {@code performWorldGenSpawning}（区块生成期），本端保留原版行为不接管。</p>
 */
@Mixin(WorldEntitySpawner.class)
public abstract class ICPMSpawnerMixin {

    @Inject(method = "findChunksForSpawning", at = @At("HEAD"), cancellable = true)
    private void icpm$findChunksForSpawning(WorldServer world, boolean spawnHostileMobs, boolean spawnPeacefulMobs,
                                            boolean spawnOnSetTickRate, CallbackInfoReturnable<Integer> cir) {
        if (spawnOnSetTickRate) {
            return;
        }
        cir.setReturnValue(ICPMSpawnerAnimals.findChunksForSpawning(world, spawnHostileMobs, spawnPeacefulMobs));
    }
}
