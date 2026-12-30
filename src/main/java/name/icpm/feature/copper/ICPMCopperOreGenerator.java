package name.icpm.feature.copper;

import name.icpm.feature.underworld.ICPMMiteOreGen;

import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraftforge.fml.common.IWorldGenerator;

import java.util.Random;

/**
 * 主世界 MITE 矿石生成（1.12.2 端，R196 1.6.4 原值）。
 *
 * <p>仅主世界（dimension 0）生成 copper/silver/mithril 三种 MITE 专属矿；
 * 具体频率/脉宽取自 R196 {@code BiomeDecorator.generateOres()}（主世界分支），
 * 由 {@link ICPMMiteOreGen#generateOverworld} 统一实现。
 * 金/铁/红石/钻石/青金石等原版矿由 MC 1.12.2 自带生成器负责，此处不重复。
 */
public class ICPMCopperOreGenerator implements IWorldGenerator {

    @Override
    public void generate(Random random, int chunkX, int chunkZ, World world,
                         IChunkGenerator chunkGenerator, IChunkProvider chunkProvider) {
        if (world.provider.getDimension() != 0) {
            return; // 仅主世界
        }
        ICPMMiteOreGen.generateOverworld(random, world, chunkX, chunkZ);
    }
}
