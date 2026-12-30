package name.icpm.feature.underworld;

import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.gen.MapGenCavesHell;
import net.minecraft.world.gen.NoiseGeneratorOctaves;
import net.minecraft.world.gen.feature.WorldGenDungeons;

import java.util.List;
import java.util.Random;

/**
 * 地下世界地形生成器（1.12.2 端，移植 R196 {@code ChunkProviderUnderworld}）。
 *
 * <p>R196 地下世界地形 = 原版地狱地形算法（noise&gt;0 才实心、noise≤0 为空气洞窟）+ 底部水带
 * （y&lt;24 处空气替换为静止水）+ 基岩顶底 + 随机蜘蛛网 + 深层地牢。本端用规范的原版噪声地形
 * 算法复刻，保留 R196 的全部噪声尺度（684.412 / 2053.236）、底部水带阈值与基岩层；仅修正了
 * R196 反编译中被位移运算符破坏的噪声明组索引，改用与 1.12.2 {@code ChunkPrimer} 一致的
 * (x*16+z)*128+y 块索引，并补一层基岩地板/天花板以保证 1.12.2 可游玩（R196 依赖其
 * underworld_y_offset 世界机制，本端不移植该 world-flag，故以基岩兜底——属平台取舍，记录口径）。
 *
 * <p>装饰（菌丝+蘑菇）、矿石、地牢在 {@link #populate(int, int)} 阶段处理。
 */
public class ICPMChunkGeneratorUnderworld implements IChunkGenerator {

    private final World world;
    private final Random rand;
    private final long seed;

    private final NoiseGeneratorOctaves noiseGen1;
    private final NoiseGeneratorOctaves noiseGen2;
    private final NoiseGeneratorOctaves noiseGen3;
    private final NoiseGeneratorOctaves noiseGen6;
    private final NoiseGeneratorOctaves noiseGen7;
    private final MapGenCavesHell caves = new MapGenCavesHell();

    private static final IBlockState STONE = Blocks.STONE.getDefaultState();
    private static final IBlockState BEDROCK = Blocks.BEDROCK.getDefaultState();
    private static final IBlockState WATER = Blocks.WATER.getDefaultState();
    private static final IBlockState AIR = Blocks.AIR.getDefaultState();

    /** R196 底部水带阈值：y < (32-8)=24 的空气替换为静止水。 */
    private static final int WATER_BAND_TOP = 24;

    public ICPMChunkGeneratorUnderworld(World world, long seed) {
        this.world = world;
        this.seed = seed;
        this.rand = new Random(seed);
        // 与 R196 ChunkProviderUnderworld 构造同序同参
        this.noiseGen1 = new NoiseGeneratorOctaves(this.rand, 16);
        this.noiseGen2 = new NoiseGeneratorOctaves(this.rand, 16);
        this.noiseGen3 = new NoiseGeneratorOctaves(this.rand, 8);
        this.noiseGen6 = new NoiseGeneratorOctaves(this.rand, 10);
        this.noiseGen7 = new NoiseGeneratorOctaves(this.rand, 16);
    }

    @Override
    public Chunk generateChunk(int cx, int cz) {
        ChunkPrimer primer = new ChunkPrimer();
        fillTerrain(primer, cx, cz);
        // 洞穴雕刻（1.12.2 MapGenCavesHell 作用于 primer；对应 R196 MapGenCavesHell）
        this.caves.generate(this.world, cx, cz, primer);
        Chunk chunk = new Chunk(this.world, primer, cx, cz);
        chunk.generateSkylightMap();
        return chunk;
    }

    /**
     * 复刻 R196 {@code generateNetherTerrain} + {@code initializeNoiseField}：用规范索引
     * (x*16+z)*128+y 填充 ChunkPrimer。噪声明组按 R196 的 (5,17,5) 粗格生成，索引对齐
     * NoiseGeneratorOctaves 内部布局 i + (j + k*17)*5（i=x 粗格, j=y 粗格, k=z 粗格），
     * 经 XZ/Y 插值覆盖完整 16×16×128。底部水带与基岩顶底在填充后处理。
     */
    private void fillTerrain(ChunkPrimer primer, int cx, int cz) {
        double[] nd4 = this.noiseGen6.generateNoiseOctaves(null, cx * 4, 0, cz * 4, 5, 1, 5, 1.0D, 0.0D, 1.0D);
        double[] nd5 = this.noiseGen7.generateNoiseOctaves(null, cx * 4, 0, cz * 4, 5, 1, 5, 100.0D, 0.0D, 100.0D);
        double[] nd1 = this.noiseGen3.generateNoiseOctaves(null, cx * 4, 0, cz * 4, 5, 17, 5, 684.412D / 80.0D, 2053.236D / 60.0D, 684.412D / 80.0D);
        double[] nd2 = this.noiseGen1.generateNoiseOctaves(null, cx * 4, 0, cz * 4, 5, 17, 5, 684.412D, 2053.236D, 684.412D);
        double[] nd3 = this.noiseGen2.generateNoiseOctaves(null, cx * 4, 0, cz * 4, 5, 17, 5, 684.412D, 2053.236D, 684.412D);

        for (int ix = 0; ix < 4; ++ix) {
            for (int iz = 0; iz < 4; ++iz) {
                // 水平变化（R196 var17/var21）：nd4/nd5 为 (5,1,5) 粗格，索引 ix + iz*5
                int k4 = ix + iz * 5;
                double var17 = (nd4[k4] + 256.0D) / 512.0D;
                if (var17 > 1.0D) var17 = 1.0D;
                double var21 = nd5[k4] / 8000.0D;
                if (var21 < 0.0D) var21 = -var21;
                if ((var21 = var21 * 3.0D - 3.0D) < 0.0D) {
                    if ((var21 /= 2.0D) < -1.0D) var21 = -1.0D;
                    var21 /= 1.4D;
                    var21 /= 2.0D;
                    var17 = 0.0D;
                } else {
                    if (var21 > 1.0D) var21 = 1.0D;
                    var21 /= 6.0D;
                }
                var17 += 0.5D;
                var21 = var21 * 17.0D / 16.0D;

                for (int iy = 0; iy < 16; ++iy) {
                    // 垂直包络（R196 var14）：cos 包络 + 底部/顶部 -10 收敛
                    double var14 = Math.cos((double) iy * Math.PI * 6.0D / 17.0D) * 2.0D;
                    double var16 = (double) iy;
                    if (iy > 17 / 2) {
                        var16 = 17 - 1 - (double) iy;
                    }
                    if (var16 < 4.0D) {
                        var16 = 4.0D - var16;
                        var14 -= var16 * var16 * var16 * 10.0D;
                    }

                    // 粗格四角基址（对齐 NoiseGeneratorOctaves 布局 i + (j + k*17)*5）
                    int k00 = ix + (iy + iz * 17) * 5;
                    int k10 = (ix + 1) + (iy + iz * 17) * 5;
                    int k01 = ix + (iy + (iz + 1) * 17) * 5;
                    int k11 = (ix + 1) + (iy + (iz + 1) * 17) * 5;
                    int k00n = ix + ((iy + 1) + iz * 17) * 5;
                    int k10n = (ix + 1) + ((iy + 1) + iz * 17) * 5;
                    int k01n = ix + ((iy + 1) + (iz + 1) * 17) * 5;
                    int k11n = (ix + 1) + ((iy + 1) + (iz + 1) * 17) * 5;

                    for (int xf = 0; xf < 4; ++xf) {
                        double var37 = (nd2[k10] - nd2[k00]) * 0.25D;
                        double var39 = (nd2[k11] - nd2[k01]) * 0.25D;
                        double var33 = nd2[k00];
                        double var35 = nd2[k01];
                        for (int zf = 0; zf < 4; ++zf) {
                            double fx = (double) xf / 4.0D;
                            double fz = (double) zf / 4.0D;
                            double var48 = (var35 - var33) * 0.25D;
                            double var46 = var33;
                            for (int yf = 0; yf < 8; ++yf) {
                                int x = xf + ix * 4;
                                int z = zf + iz * 4;
                                int y = iy * 8 + yf;

                                double var24lo = blend(nd1[k00], nd1[k10], nd1[k01], nd1[k11], fx, fz);
                                double var24hi = blend(nd1[k00n], nd1[k10n], nd1[k01n], nd1[k11n], fx, fz);
                                double var28lo = blend(nd2[k00], nd2[k10], nd2[k01], nd2[k11], fx, fz);
                                double var28hi = blend(nd2[k00n], nd2[k10n], nd2[k01n], nd2[k11n], fx, fz);
                                double var30lo = blend(nd3[k00], nd3[k10], nd3[k01], nd3[k11], fx, fz);
                                double var30hi = blend(nd3[k00n], nd3[k10n], nd3[k01n], nd3[k11n], fx, fz);

                                double yfrac = (double) yf / 8.0D;
                                double var32 = (lerp(var24lo, var24hi, yfrac) / 10.0D + 1.0D) / 2.0D;
                                double var28 = lerp(var28lo, var28hi, yfrac);
                                double var30 = lerp(var30lo, var30hi, yfrac);
                                double var24 = var32 < 0.0D ? var28
                                        : (var32 > 1.0D ? var30 : var28 + (var30 - var28) * var32);
                                var24 -= var14;

                                // 顶部收敛（R196：粗格 iy > par6-4 即 >13，向 -10 收敛）
                                if (iy > 13) {
                                    double topf = (double) (iy - 13) / 3.0D;
                                    var24 = var24 * (1.0D - topf) + -10.0D * topf;
                                }

                                IBlockState state;
                                if (var24 > 0.0D) {
                                    state = STONE;
                                } else if (y < WATER_BAND_TOP) {
                                    state = WATER;
                                } else {
                                    state = AIR;
                                }
                                // 基岩地板 / 天花板（R196 replaceBlocksForBiome：顶/底 0..5 随机基岩；
                                // 本端不移植 underworld_y_offset，统一补基岩保证可游玩）
                                if (y <= 4 && this.rand.nextDouble() < 0.5D) {
                                    state = BEDROCK;
                                } else if (y >= 124 && this.rand.nextDouble() < 0.6D) {
                                    state = BEDROCK;
                                }
                                primer.setBlockState(x, y, z, state);
                                var46 += var48;
                            }
                            var33 += var37;
                            var35 += var39;
                        }
                    }
                }
            }
        }
    }

    /** 双线性插值取粗格四角噪声（R196 跨 X/Z 的 (var18-var14)/(var20-var16) 插值）。 */
    private static double blend(double a, double b, double c, double d, double fx, double fz) {
        double top = a + (b - a) * fx;
        double bot = c + (d - c) * fx;
        return top + (bot - top) * fz;
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    @Override
    public void populate(int x, int z) {
        this.rand.setSeed((long) x * 341873128712L + (long) z * 132897987541L + this.seed);
        BlockPos center = new BlockPos(x * 16 + 8, 0, z * 16 + 8);

        // 地牢（R196 ChunkProviderUnderworld.populate 的 dungeon 逻辑：深层 y=20..60 随机 16 处）
        for (int i = 0; i < 16; i++) {
            int dx = x * 16 + this.rand.nextInt(16) + 8;
            int dy = 20 + this.rand.nextInt(40);
            int dz = z * 16 + this.rand.nextInt(16) + 8;
            new WorldGenDungeons().generate(this.world, this.rand, new BlockPos(dx, dy, dz));
        }

        // 矿石（深层区域 ×8，adamantium 仅地下世界）
        ICPMMiteOreGen.generateUnderworld(this.rand, this.world, x, z, true);

        // 地下世界群系装饰（菌丝 + 蘑菇）
        Biome biome = this.world.getBiome(center);
        biome.decorate(this.world, this.rand, center);
    }

    @Override
    public boolean generateStructures(Chunk chunk, int x, int z) {
        return false;
    }

    @Override
    public List<Biome.SpawnListEntry> getPossibleCreatures(net.minecraft.entity.EnumCreatureType type, BlockPos pos) {
        Biome biome = this.world.getBiome(pos);
        return biome.getSpawnableList(type);
    }

    @Override
    public BlockPos getNearestStructurePos(World w, String name, BlockPos pos, boolean find) {
        return null;
    }

    @Override
    public void recreateStructures(Chunk chunk, int x, int z) {
    }

    @Override
    public boolean isInsideStructure(World w, String name, BlockPos pos) {
        return false;
    }
}
