package name.icpm.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * R196 洞穴网络体素生成器（忠实移植 CaveNetworkGenerator.java + MapGenCaveNetwork.java）。
 *
 * <p>R196 判决源：
 * <ul>
 *   <li>{@code CaveNetworkGenerator.java:31-52} 构造器：seed 播种（legacy 时 nextInt(200)/nextInt(2)/nextLong()，
 *       否则 nextInt()），size 64×48×64，volume = size_x*size_y*size_z。</li>
 *   <li>{@code CaveNetworkGenerator.java:383-409} generate()：smoothening 三元组由 3 种随机分支生成，
 *       generateShell(s0) → generateInterior(s1) → applyWallMask(s2) → removePockmarks()。</li>
 *   <li>{@code CaveNetworkGenerator.java:259-260} getIndex(x,y,z) = x + (z&lt;&lt;6) + (y&lt;&lt;12)，
 *       即 size_x=64, size_z=64 固定，y 步长 4096。</li>
 *   <li>{@code MapGenCaveNetwork.java:64-99} isOriginOfCaveNetwork：
 *       距世界原点 &gt;= 1000 且 rand.nextInt(200)==0，排除 range+1..3 内已有 origin，
 *       seed==1 且 chunk(-14,29) 为固定特例。</li>
 *   <li>{@code MapGenCaveNetwork.java:46-62} getOrCreateCaveNetworkStub：
 *       距原点 &gt;= 1500 且 rand.nextInt(8)==0 时菌丝变体，size 64/48/64，
 *       allowsWater/allowsLava 各 rand.nextInt(3)&gt;0。</li>
 *   <li>{@code CaveNetworkGenerator.java:411-443} apply：逐体素写 air/stone，菌丝变体在最低空气层上铺 mycelium。</li>
 * </ul>
 *
 * <p>平台适配：R196 用 java.util.Random 按世界种子派生，这里保持同一 RNG 语义（{@link Random}），
 * 用 chunk 坐标 hash 作为缓存键；1.21 的 ChunkAccess 直接 setBlockState，Y 基准取 minY+8
 * （对应 R196 block_ids 索引里 y 从 8 起、size_y=48 的布局）。
 */
public final class ICPMCaveNetwork {

    private static final int SIZE_X = 64;
    private static final int SIZE_Y = 48;
    private static final int SIZE_Z = 64;
    private static final int SIZE_XZ = SIZE_X * SIZE_Z; // 4096
    private static final byte CELL_AIR = 0;
    private static final byte CELL_WALL = 1;
    private static final int RANGE = 3;
    private static final double MIN_ORIGIN_DISTANCE = 1000.0;
    private static final double MIN_MYCELIUM_DISTANCE = 1500.0;

    /** R196 MapGenCaveNetwork.java:55-57 / CaveNetworkStub.java:28-31 的 seed==1 固定特例。 */
    private static final long FIXED_SEED = 2617667064333438329L;
    private static final int FIXED_CHUNK_X = -14;
    private static final int FIXED_CHUNK_Z = 29;
    private static final long FIXED_LEGACY_SEED = 2375913967323326907L;

    private final int originChunkX;
    private final int originChunkZ;
    private final boolean hasMycelium;
    private final boolean legacySeed;
    /** R196 CaveNetworkGenerator.java:476-484：整张网络的最低空气 cell（用于菌丝地板 refinement）。 */
    private final int globalLowestAirCell;
    private final Random rand;
    private final byte[] cells = new byte[SIZE_X * SIZE_Y * SIZE_Z];
    private final byte[] cellsCopy = new byte[cells.length];
    private final byte[] wallMask = new byte[cells.length];

    private ICPMCaveNetwork(int originChunkX, int originChunkZ, long seed, boolean hasMycelium, boolean legacySeed) {
        this.originChunkX = originChunkX;
        this.originChunkZ = originChunkZ;
        this.hasMycelium = hasMycelium;
        this.legacySeed = legacySeed;
        if (legacySeed) {
            this.rand = new Random(seed);
            this.rand.nextInt(200);
            this.rand.nextInt(2);
            this.rand.nextLong();
        } else {
            this.rand = new Random(seed);
            this.rand.nextInt();
        }
        generate();

        // R196 CaveNetworkGenerator.java:476-484：整张网络的最低空气 cell
        int lowest = SIZE_Y;
        for (int x = 0; x < SIZE_X; ++x) {
            search:
            for (int z = 0; z < SIZE_Z; ++z) {
                for (int y = 0; y < lowest; ++y) {
                    if (getValueAt(x, y, z) == CELL_AIR) {
                        lowest = y;
                        continue search;
                    }
                }
            }
        }
        this.globalLowestAirCell = lowest;
    }

    // -------------------------------------------------------------------------
    // origin 判定与 stub（对应 MapGenCaveNetwork.java）
    // -------------------------------------------------------------------------

    /**
     * 判定 chunk 是否洞穴网络原点。R196 MapGenCaveNetwork.java:64-99：
     * isGenAllowedInBiome(biome) = biome != ocean（:115-117），距离 &gt;= 1000，
     * rand.nextInt(200)==0，且沿 +x/+z 方向 range+1..3 内无其它 origin（避免网络重叠）。
     */
    private static boolean isOriginOfCaveNetwork(long worldSeed, BiomeManager biomes,
                                                 int chunkX, int chunkZ, Random rand) {
        if (!isGenAllowedInChunk(biomes, chunkX, chunkZ)) {
            return false;
        }
        // R196 MapGenBase.java:23-32 的 chunk 派生种子算法（逐位复现）
        rand.setSeed(worldSeed);
        long seedA = rand.nextLong();
        long seedB = rand.nextLong();
        long seedC = (long) chunkX * seedA;
        long seedD = (long) chunkZ * seedB;
        long chunkSeed = seedC ^ seedD ^ worldSeed;
        rand.setSeed(chunkSeed);

        double distance = Math.hypot(chunkX * 16.0, chunkZ * 16.0);

        if (worldSeed == 1L && chunkX == FIXED_CHUNK_X && chunkZ == FIXED_CHUNK_Z) {
            return true;
        }
        if (distance >= MIN_ORIGIN_DISTANCE && rand.nextInt(200) == 0) {
            // R196 :83-94 临时把 this.rand 换成 new Random() 做递归检查，结束后还原；
            // 递归内部会自行 setSeed(worldSeed)，所以传独立 Random 即可，不污染外层序列。
            for (int ox = chunkX + 1; ox <= chunkX + RANGE; ++ox) {
                for (int oz = chunkZ + 1; oz <= chunkZ + RANGE; ++oz) {
                    if (!isGenAllowedInChunk(biomes, ox, oz)) {
                        return false;
                    }
                    if (isOriginOfCaveNetwork(worldSeed, biomes, ox, oz, new Random())) {
                        return false;
                    }
                }
            }
            return true;
        }
        return false;
    }

    /**
     * R196 MapGenCaveNetwork.java:115-117：biome != ocean。
     *
     * <p>不可用 {@code BiomeManager.getBiome(BlockPos)}：它经由 {@code LevelReader.getNoiseBiome}
     * → {@code ServerChunkCache.getChunk} → {@code CompletableFuture.join()}，在 applyCarvers 的
     * 异步生成线程上会阻塞等待尚未就绪的区块，导致区块生成线程池死锁（加载地形卡死）。
     * 调用方传入的是 applyCarvers 内部替换后的纯噪声 BiomeManager，此处用
     * {@code getNoiseBiomeAtQuart} 直接命中其 NoiseBiomeSource，零区块缓存依赖；
     * Y 取海平面附近 quart=15（Y=60），等价 R196 的按坐标群系查询。
     */
    private static boolean isGenAllowedInChunk(BiomeManager biomes, int chunkX, int chunkZ) {
        Holder<Biome> biome = biomes.getNoiseBiomeAtQuart(chunkX * 4, 15, chunkZ * 4);
        return !biome.is(net.minecraft.world.level.biome.Biomes.OCEAN)
                && !biome.is(net.minecraft.world.level.biome.Biomes.DEEP_OCEAN);
    }

    /**
     * 找当前 chunk 所属的洞穴网络。R196 MapGenCaveNetwork.java:101-112：
     * 遍历 origin ∈ [chunkX-RANGE, chunkX] × [chunkZ-RANGE, chunkZ]，命中即返回该网络。
     */
    @Nullable
    public static ICPMCaveNetwork networkForChunk(long worldSeed, BiomeManager biomes,
                                                  int chunkX, int chunkZ,
                                                  Map<Long, ICPMCaveNetwork> cache) {
        Random rand = new Random();
        for (int ox = chunkX - RANGE; ox <= chunkX; ++ox) {
            for (int oz = chunkZ - RANGE; oz <= chunkZ; ++oz) {
                if (!isOriginOfCaveNetwork(worldSeed, biomes, ox, oz, rand)) {
                    continue;
                }
                long hash = chunkHash(ox, oz);
                ICPMCaveNetwork network = cache.get(hash);
                if (network != null) {
                    return network;
                }
                network = buildStub(worldSeed, ox, oz);
                if (network != null) {
                    cache.put(hash, network);
                    return network;
                }
            }
        }
        return null;
    }

    /** R196 MapGenCaveNetwork.java:46-62 + CaveNetworkStub.java:21-39。 */
    @Nullable
    private static ICPMCaveNetwork buildStub(long worldSeed, int ox, int oz) {
        double distance = Math.hypot(ox * 16.0, oz * 16.0);
        // R196 MapGenCaveNetwork.java:69-82 + :53-58：
        // isOriginOfCaveNetwork 里 rand 已被 setSeed(chunk_seed) 并消费一次 nextInt(200)，
        // 随后 getOrCreateCaveNetworkStub 在这个 rand 上继续 nextInt(8)/nextLong/nextInt(3)×2。
        Random rand = new Random();
        rand.setSeed(worldSeed);
        long seedA = rand.nextLong();
        long seedB = rand.nextLong();
        long chunkSeed = (long) ox * seedA ^ (long) oz * seedB ^ worldSeed;
        rand.setSeed(chunkSeed);
        // :78-81 固定种子特例走 :55 直接建 stub，未消费 :82 的 nextInt(200)
        boolean fixedSpecial = worldSeed == 1L && ox == FIXED_CHUNK_X && oz == FIXED_CHUNK_Z;
        if (!fixedSpecial) {
            rand.nextInt(200);
        }

        boolean hasMycelium = distance >= MIN_MYCELIUM_DISTANCE && rand.nextInt(8) == 0;
        long seed = rand.nextLong();
        boolean legacySeed = false;
        if (worldSeed == 1L && ox == FIXED_CHUNK_X && oz == FIXED_CHUNK_Z) {
            seed = FIXED_SEED;
        }
        if (seed == FIXED_SEED && ox == FIXED_CHUNK_X && oz == FIXED_CHUNK_Z) {
            hasMycelium = true;
            legacySeed = true;
            // R196 CaveNetworkStub.java:28-31：此特例的 legacy seed 固定
        }
        rand.nextInt(3); // allowsWater（R196 未在生成器中使用，保留 RNG 消费顺序）
        rand.nextInt(3); // allowsLava
        return new ICPMCaveNetwork(ox, oz, legacySeed ? FIXED_LEGACY_SEED : seed, hasMycelium, legacySeed);
    }

    /** R196 Chunk.getChunkCoordsHash 的等价 hash（区分正负坐标）。 */
    private static long chunkHash(int x, int z) {
        return (((long) x) << 32) ^ (z & 0xFFFFFFFFL);
    }

    // -------------------------------------------------------------------------
    // 体素生成（对应 CaveNetworkGenerator.java）
    // -------------------------------------------------------------------------

    private int getIndex(int x, int y, int z) {
        return x + (z << 6) + (y << 12);
    }

    private void setValueAt(int x, int y, int z, int value) {
        cells[getIndex(x, y, z)] = (byte) value;
    }

    private byte getValueAt(int x, int y, int z) {
        return cells[getIndex(x, y, z)];
    }

    private void fill(int value) {
        Arrays.fill(cells, (byte) value);
    }

    private void fill(int value, float percentage) {
        for (int i = 0; i < cells.length; ++i) {
            if (rand.nextFloat() < percentage) {
                cells[i] = (byte) value;
            }
        }
    }

    /** R196 CaveNetworkGenerator.java:73-90。 */
    private void fillRandomSubVolumeWithBias(float bias, float minFraction, float maxFraction) {
        int sx, sy, sz;
        float fraction;
        do {
            sx = rand.nextInt(SIZE_X) + 1;
            sy = rand.nextInt(SIZE_Y) + 1;
            sz = rand.nextInt(SIZE_Z) + 1;
            fraction = (float) (sx * sy * sz) / (float) cells.length;
        } while (fraction < minFraction || fraction > maxFraction);
        int x = rand.nextBoolean() ? 0 : SIZE_X - sx;
        int y = rand.nextBoolean() ? 0 : SIZE_Y - sy;
        int z = rand.nextBoolean() ? 0 : SIZE_Z - sz;
        for (int dx = 0; dx < sx; ++dx) {
            for (int dz = 0; dz < sz; ++dz) {
                for (int dy = 0; dy < sy; ++dy) {
                    setValueAt(x + dx, y + dy, z + dz, rand.nextFloat() < bias ? 0 : 1);
                }
            }
        }
    }

    /** R196 CaveNetworkGenerator.java:92-104。 */
    private void fillBottomHalfWithAirBias() {
        float bias = 0.51f + rand.nextFloat() * 0.01f;
        for (int x = 0; x < SIZE_X; ++x) {
            for (int z = 0; z < SIZE_Z; ++z) {
                for (int y = 0; y < SIZE_Y / 2; ++y) {
                    setValueAt(x, y, z, rand.nextFloat() < bias ? 0 : 1);
                }
            }
        }
    }

    private void raiseFloor() {
        int amount = rand.nextInt(SIZE_Y / 2 + 1);
        for (int x = 0; x < SIZE_X; ++x) {
            for (int z = 0; z < SIZE_Z; ++z) {
                for (int y = 0; y < amount; ++y) {
                    setValueAt(x, y, z, rand.nextFloat() < 0.47f ? 0 : 1);
                }
            }
        }
    }

    private void lowerCeiling() {
        int amount = rand.nextInt(SIZE_Y / 2 + 1);
        for (int x = 0; x < SIZE_X; ++x) {
            for (int z = 0; z < SIZE_Z; ++z) {
                for (int y = SIZE_Y - amount; y < SIZE_Y; ++y) {
                    setValueAt(x, y, z, rand.nextFloat() < 0.47f ? 0 : 1);
                }
            }
        }
    }

    /** R196 CaveNetworkGenerator.java:128-157。 */
    private void generateInterior(int smoothening) {
        fill(CELL_WALL);
        fill(CELL_AIR, 0.5f);
        // R196 CaveNetworkGenerator.java:131/134/138：legacy seed 变体跳过这三次 nextBoolean
        boolean legacy = this.legacySeed;
        if (!legacy && rand.nextBoolean()) {
            fillRandomSubVolumeWithBias(0.51f, 0.0f, 0.5f);
        }
        if (!legacy && rand.nextBoolean()) {
            fillRandomSubVolumeWithBias(0.49f, 0.0f, 0.5f);
        }
        if (hasMycelium) {
            if (!legacy && rand.nextBoolean()) {
                lowerCeiling();
            }
            fillBottomHalfWithAirBias();
        } else {
            if (rand.nextBoolean()) {
                fillRandomSubVolumeWithBias(0.48f, 0.0f, 0.5f);
            }
            if (rand.nextFloat() < 0.8f) {
                if (rand.nextBoolean()) {
                    raiseFloor();
                } else {
                    lowerCeiling();
                }
            } else if (rand.nextBoolean()) {
                fillBottomHalfWithAirBias();
            }
        }
        smoothen(smoothening);
    }

    /** R196 CaveNetworkGenerator.java:198-232（use_optimized_code=true 分支）。 */
    private void excavate(int iterations) {
        for (int i = 0; i < iterations; ++i) {
            System.arraycopy(cells, 0, cellsCopy, 0, cells.length);
            for (int x = 1; x < SIZE_X - 1; ++x) {
                for (int z = 1; z < SIZE_Z - 1; ++z) {
                    for (int y = 1; y < SIZE_Y - 1; ++y) {
                        int index = x + z * SIZE_X + y * SIZE_XZ;
                        if (cellsCopy[index] != CELL_AIR) {
                            continue;
                        }
                        switch (rand.nextInt(6)) {
                            case 0 -> cells[index - SIZE_XZ] = CELL_AIR;
                            case 1 -> cells[index + SIZE_XZ] = CELL_AIR;
                            case 2 -> cells[index - 1] = CELL_AIR;
                            case 3 -> cells[index + 1] = CELL_AIR;
                            case 4 -> cells[index - SIZE_X] = CELL_AIR;
                            default -> cells[index + SIZE_X] = CELL_AIR;
                        }
                    }
                }
            }
        }
    }

    /** R196 CaveNetworkGenerator.java:234-257。 */
    private void generateShell(int smoothening) {
        fill(CELL_WALL);
        float centerX = (float) SIZE_X * 0.5f;
        float centerZ = (float) SIZE_Z * 0.5f;
        boolean raisedFloor = hasMycelium || rand.nextBoolean();
        for (int x = 16; x < SIZE_X - 16; ++x) {
            for (int z = 16; z < SIZE_Z - 16; ++z) {
                int y = raisedFloor ? 24 : 16;
                while (y < SIZE_Y - 16) {
                    float dx = (float) x + 0.5f - centerX;
                    float dz = (float) z + 0.5f - centerZ;
                    if (dx * dx + dz * dz <= 256.0f) {
                        setValueAt(x, y, z, CELL_AIR);
                    }
                    ++y;
                }
            }
        }
        excavate(Math.max(SIZE_X / 2, Math.max(SIZE_Z / 2, SIZE_Y / 2)));
        smoothen(smoothening);
        System.arraycopy(cells, 0, wallMask, 0, cells.length);
    }

    /** R196 CaveNetworkGenerator.java:303-331（smoothen_optimized）。 */
    private void smoothen() {
        System.arraycopy(cells, 0, cellsCopy, 0, cells.length);
        int[] deltas = new int[27];
        int idx = -1;
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dz = -1; dz <= 1; ++dz) {
                for (int dy = -1; dy <= 1; ++dy) {
                    deltas[++idx] = dx + dz * SIZE_X + dy * SIZE_XZ;
                }
            }
        }
        for (int y = 1; y < SIZE_Y - 1; ++y) {
            int index = y * SIZE_XZ;
            for (int z = 1; z < SIZE_Z - 1; ++z) {
                index += SIZE_X;
                for (int x = 1; x < SIZE_X - 1; ++x) {
                    byte wall = cellsCopy[++index];
                    if (wall == CELL_AIR) {
                        wall = CELL_WALL;
                    }
                    int numWalls = 0;
                    for (int i = 0; i < deltas.length; ++i) {
                        if (cellsCopy[index + deltas[i]] == CELL_AIR) {
                            continue;
                        }
                        ++numWalls;
                        if (numWalls > 13) {
                            break;
                        }
                    }
                    cells[index] = numWalls < 14 ? CELL_AIR : wall;
                }
                index -= SIZE_X - 2;
            }
        }
    }

    private void smoothen(int iterations) {
        for (int i = 0; i < iterations; ++i) {
            smoothen();
        }
    }

    /** R196 CaveNetworkGenerator.java:339-345。 */
    private void applyWallMask(int smoothening) {
        for (int i = 0; i < cells.length; ++i) {
            if (wallMask[i] == CELL_AIR) {
                continue;
            }
            cells[i] = wallMask[i];
        }
        smoothen(smoothening);
    }

    /** R196 CaveNetworkGenerator.java:347-381：清掉边界上的孤立小孔。 */
    private void removePockmarks() {
        int index;
        for (int x = 0; x < SIZE_X; ++x) {
            for (int z = 0; z < SIZE_Z; ++z) {
                index = getIndex(x, 0, z);
                if (cells[index] == CELL_AIR && cells[index + SIZE_XZ] != CELL_AIR) {
                    cells[index] = CELL_WALL;
                }
                index = getIndex(x, SIZE_Y - 1, z);
                if (cells[index] != CELL_AIR && cells[index - SIZE_XZ] == CELL_AIR) {
                    cells[index] = CELL_WALL;
                }
            }
        }
        for (int x = 0; x < SIZE_X; ++x) {
            for (int y = 0; y < SIZE_Y; ++y) {
                index = getIndex(x, y, 0);
                if (cells[index] == CELL_AIR && cells[index + SIZE_X] != CELL_AIR) {
                    cells[index] = CELL_WALL;
                }
                index = getIndex(x, y, SIZE_Z - 1);
                if (cells[index] != CELL_AIR && cells[index - SIZE_X] == CELL_AIR) {
                    cells[index] = CELL_WALL;
                }
            }
        }
        for (int z = 0; z < SIZE_Z; ++z) {
            for (int y = 0; y < SIZE_Y; ++y) {
                index = getIndex(0, y, z);
                if (cells[index] == CELL_AIR && cells[index + 1] != CELL_AIR) {
                    cells[index] = CELL_WALL;
                }
                index = getIndex(SIZE_X - 1, y, z);
                if (cells[index] != CELL_AIR && cells[index - 1] == CELL_AIR) {
                    cells[index] = CELL_WALL;
                }
            }
        }
    }

    /** R196 CaveNetworkGenerator.java:383-409。 */
    private void generate() {
        int[] smoothening = new int[3];
        int ran = rand.nextInt(3);
        if (ran == 0) {
            smoothening[0] = 2;
            smoothening[1] = rand.nextInt(57) + 8;
            smoothening[2] = 2 - smoothening[0];
        } else if (ran == 1) {
            smoothening[0] = rand.nextInt(3);
            int total = rand.nextInt(57) + 8;
            smoothening[1] = rand.nextInt(total + 1);
            smoothening[2] = total - smoothening[1];
            if (smoothening[0] + smoothening[2] < 2) {
                smoothening[1] -= 2;
                smoothening[2] += 2;
            }
        } else {
            smoothening[0] = 0;
            smoothening[1] = 0;
            smoothening[2] = rand.nextInt(57) + 8;
        }
        generateShell(smoothening[0]);
        generateInterior(smoothening[1]);
        applyWallMask(smoothening[2]);
        removePockmarks();
    }

    // -------------------------------------------------------------------------
    // 应用到区块（对应 CaveNetworkGenerator.apply(chunk_x, chunk_z, ..., block_ids)）
    // -------------------------------------------------------------------------

    /**
     * R196 CaveNetworkGenerator.java:454-513：把网络体素写进当前 chunk。
     * R196 的 block_ids 索引是 (lx*16+lz)*128 + cell_y + 8，即绝对 Y=8..55（size_y=48）。
     * 这是 R196 世界高度 0..127 的绝对坐标，不是相对维度底部；1.21 主世界 min_y=-64
     * 但该网络仍固定在 Y=8..55（海平面 63 之下、基岩之上）。
     * R196 只挖 air（0），不覆盖非空气方块（保留基岩/矿脉）。
     */
    public void apply(ChunkAccess chunk, int chunkX, int chunkZ) {
        int shiftX = (chunkX - originChunkX) * 16;
        int shiftZ = (chunkZ - originChunkZ) * 16;
        int baseY = 8;
        for (int lx = 0; lx < 16; ++lx) {
            for (int lz = 0; lz < 16; ++lz) {
                for (int cellY = 0; cellY < SIZE_Y; ++cellY) {
                    if (getValueAt(shiftX + lx, cellY, shiftZ + lz) != CELL_AIR) {
                        continue;
                    }
                    int worldY = baseY + cellY;
                    if (!chunk.isInsideBuildHeight(worldY)) {
                        continue;
                    }
                    BlockPos pos = new BlockPos(chunkX * 16 + lx, worldY, chunkZ * 16 + lz);
                    BlockState state = chunk.getBlockState(pos);
                    if (state.isAir() || state.getBlock() == Blocks.BEDROCK) {
                        continue;
                    }
                    chunk.setBlockState(pos, Blocks.CAVE_AIR.defaultBlockState(), 3);
                }
            }
        }
        // R196 CaveNetworkGenerator.java:460-493 菌丝变体：全局最低空气层之上铺 mycelium/stone 地板
        if (hasMycelium) {
            int lowestAirCell = globalLowestAirCell;
            for (int lx = 0; lx < 16; ++lx) {
                for (int lz = 0; lz < 16; ++lz) {
                    for (int cellY = Math.max(lowestAirCell, 1);
                         cellY < Math.min(lowestAirCell + 6, SIZE_Y - 1); ++cellY) {
                        if (getValueAt(shiftX + lx, cellY, shiftZ + lz) != CELL_AIR
                                || getValueAt(shiftX + lx, cellY - 1, shiftZ + lz) != CELL_WALL) {
                            continue;
                        }
                        int worldY = baseY + cellY;
                        if (!chunk.isInsideBuildHeight(worldY)) {
                            continue;
                        }
                        BlockPos floor = new BlockPos(chunkX * 16 + lx, worldY, chunkZ * 16 + lz);
                        BlockPos above = floor.above();
                        boolean openAbove = !chunk.isInsideBuildHeight(above.getY())
                                || chunk.getBlockState(above).isAir();
                        chunk.setBlockState(floor, (openAbove ? Blocks.MYCELIUM : Blocks.STONE).defaultBlockState(), 3);
                        // R196 :490：地板正下方一格强制 stone，防止沙砾塌陷穿入洞穴
                        BlockPos below = floor.below();
                        if (chunk.isInsideBuildHeight(below.getY())) {
                            chunk.setBlockState(below, Blocks.STONE.defaultBlockState(), 3);
                        }
                    }
                }
            }
        }

        // R196 CaveNetworkGenerator.java:446-452 / 504-511：
        // 对每个 (lx,lz) 找到网络内最高空气 cell，若其正上方是会下落的方块则加固
        for (int lx = 0; lx < 16; ++lx) {
            for (int lz = 0; lz < 16; ++lz) {
                for (int cellY = SIZE_Y - 1; cellY >= 0; --cellY) {
                    if (getValueAt(shiftX + lx, cellY, shiftZ + lz) != CELL_AIR) {
                        continue;
                    }
                    int worldY = baseY + cellY;
                    if (chunk.isInsideBuildHeight(worldY + 1)) {
                        replaceBlockAboveIfUnstable(chunk, chunkX * 16 + lx, worldY + 1, chunkZ * 16 + lz,
                                chunk.isInsideBuildHeight(worldY + 2));
                    }
                    break;
                }
            }
        }
    }

    /** R196 CaveNetworkGenerator.java:446-452：洞顶下落方块加固（沙→砂岩，水上方→黏土，其余→石头）。 */
    private static void replaceBlockAboveIfUnstable(ChunkAccess chunk, int x, int y, int z, boolean hasY2) {
        BlockPos above = new BlockPos(x, y, z);
        BlockState state = chunk.getBlockState(above);
        if (!(state.getBlock() instanceof FallingBlock)) {
            return;
        }
        boolean waterAbove = hasY2 && chunk.getBlockState(above.above()).getBlock() == Blocks.WATER;
        BlockState replacement = waterAbove ? Blocks.CLAY.defaultBlockState()
                : state.getBlock() == Blocks.SAND ? Blocks.SANDSTONE.defaultBlockState()
                : Blocks.STONE.defaultBlockState();
        chunk.setBlockState(above, replacement, 3);
    }

    public int getOriginChunkX() {
        return originChunkX;
    }

    public int getOriginChunkZ() {
        return originChunkZ;
    }
}
