package name.icpm.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import name.icpm.worldgen.ICPMCaveNetwork;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * R196 洞穴网络挂接（忠实移植 ChunkProviderGenerate.java:275-277 在主世界生成阶段调用
 * cave_network_generator.generate）。
 *
 * <p>R196 判决源：
 * <ul>
 *   <li>{@code ChunkProviderGenerate.java:275-277}：
 *       {@code if (worldInfo.getEarliestMITEReleaseRunIn() >= 139) cave_network_generator.generate(...)}
 *       —— 仅主世界 ChunkProviderGenerate 调用；地下世界用 MapGenCavesHell，无此网络。</li>
 *   <li>{@code MapGenCaveNetwork.java:24-31}：generate() 先 getCaveNetworkStubAt，
 *       stub 非空才挖洞。</li>
 * </ul>
 *
 * <p>1.21.11 注入 {@link NoiseBasedChunkGenerator#applyCarvers} 的 RETURN：此时地形已生成、
 * 原版 carver 已跑完，与原版顺序（cave → ravine → cave_network）一致。仅在 {@link Level#OVERWORLD}
 * 生效，并按世界 seed 分桶缓存生成的体素网络（R196 的 cached_cave_network_generators）。
 *
 * <p>群系查询必须用 {@code applyCarvers} 内部经 {@code withDifferentSource} 替换后的纯噪声
 * BiomeManager，不可用方法参数里的原始 BiomeManager（其 source 走 ServerChunkCache.getChunk
 * → CompletableFuture.join()，在异步生成工作线程上会死锁）。用 ThreadLocal 逐线程捕获，
 * 避免多个工作线程并发调用时互相覆盖。
 */
@Mixin(NoiseBasedChunkGenerator.class)
public abstract class CaveNetworkGenerationMixin {

    /** 世界 seed → (origin chunk hash → 网络)，对应 R196 MapGenCaveNetwork 的实例级缓存。
     *  ！1.21 区块雕刻可能多线程并行，用并发容器避免 HashMap 扩容死循环。 */
    private static final Map<Long, Map<Long, ICPMCaveNetwork>> CACHE = new ConcurrentHashMap<>();

    @Unique
    private final ThreadLocal<BiomeManager> icpm$pureBiomes = new ThreadLocal<>();

    @WrapOperation(
            method = "applyCarvers",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/biome/BiomeManager;withDifferentSource(Lnet/minecraft/world/level/biome/BiomeManager$NoiseBiomeSource;)Lnet/minecraft/world/level/biome/BiomeManager;")
    )
    private BiomeManager icpm$capturePureBiomes(BiomeManager receiver,
                                                BiomeManager.NoiseBiomeSource source,
                                                Operation<BiomeManager> original) {
        BiomeManager pure = original.call(receiver, source);
        this.icpm$pureBiomes.set(pure);
        return pure;
    }

    @Inject(method = "applyCarvers", at = @At("RETURN"))
    private void icpm$generateCaveNetwork(WorldGenRegion level, long seed, RandomState randomState,
                                          BiomeManager biomeManager, StructureManager structureManager,
                                          ChunkAccess chunk, CallbackInfo ci) {
        BiomeManager pure = this.icpm$pureBiomes.get();
        this.icpm$pureBiomes.remove();
        if (pure == null || !Level.OVERWORLD.equals(level.getLevel().dimension())) {
            return;
        }

        Map<Long, ICPMCaveNetwork> worldCache = CACHE.computeIfAbsent(seed, k -> new ConcurrentHashMap<>());
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        ICPMCaveNetwork network = ICPMCaveNetwork.networkForChunk(seed, pure, chunkX, chunkZ, worldCache);
        if (network == null) {
            return;
        }
        network.apply(chunk, chunkX, chunkZ);
    }
}
