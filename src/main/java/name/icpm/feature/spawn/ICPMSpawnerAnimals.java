package name.icpm.feature.spawn;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.block.BlockHugeMushroom;
import net.minecraft.block.BlockSlab;
import net.minecraft.block.BlockStairs;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.monster.EntityGhast;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.WeightedRandom;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.biome.Biome;

import name.icpm.feature.mob.spider.EntityPhaseSpider;
import name.icpm.feature.moon.ICPMMoonPhase;

/**
 * R196 怪物 / 和平生物生成调度（{@code SpawnerAnimals}）的 1.12.2 移植。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，{@code net/minecraft/src/SpawnerAnimals.java}）：
 * <ul>
 *   <li>{@code :404-437 performRandomLivingEntitySpawning} —— 每 tick 一次的顶层调度：
 *       深层（y&lt;60）以 {@code 0.1 × modifier} 概率、地表（y≥60）以 {@code 0.17 × modifier} 概率
 *       分别触发一次 {@code trySpawningHostileMobs}；和平生物只在 {@code timeOfDay % 400 == 0} 时尝试，
 *       动物额外要求蓝月夜（{@code isBlueMoonAnimalSpawningPeriod}）；</li>
 *   <li>{@code :375-402 calcEffectiveHostileMobSpawningRateModifier} —— 生成率修正系数：
 *       非主世界恒 0.25；主世界按三个随机状态计数器（减少 ×0.5 / 增加 ×2 / 停止 =0）
 *       各自以 1/24000 概率触发、持续随机 tick；系小于 1 且处于血月或雷暴时抬回 1.0；</li>
 *   <li>{@code :55-108 setEligibleChunksForSpawning} —— 17×17 区块窗口（内圈可生成、外圈只占位），
 *       并带「玩家附近怪物密度上限」：主世界 {@code 8 × (1 + (64 - 玩家脚部Y)/32)}，
 *       夜间血月下限 ×1.5、满月下限 ×1.25，最低 8；其它维度恒 8；
 *       玩家 32×8×32 范围内 {@code IMob} 超过该上限即不为该玩家生成；</li>
 *   <li>{@code :135-286 trySpawningHostileMobs} —— 上限 {@code maxNumberOfCreature × 窗口区块数 / 256}
 *       （深层再 ×2）；生成为 3 轮 × 每轮最多 4 次重试；夜间露天生成还要过月相骰：
 *       蓝月 1/54、血月 1/2、满月 1/3、新月 1/6、平常 1/4；白天露天不生成亡灵；</li>
 *   <li>{@code :296-373 trySpawningPeacefulMobs} —— 与怪物同构，但无月相骰、无深层/地表之分；</li>
 *   <li>{@code World.java:3897-3911 countMobs} —— 按 y&lt;60 / y≥60 两段分别统计 {@code IMob}。</li>
 * </ul>
 *
 * <p><b>平台差异（口径与取舍，逐条记录，未静默跳过）</b>：
 * <ul>
 *   <li>{@code world.getSuitableCreature(type,x,y,z)}：1.12.2 无此方法，用
 *       {@code Biome.getSpawnableList(type)} + {@link WeightedRandom} 等价替代（R196 内部即按群系生成表加权）；</li>
 *   <li>{@code canCreatureTypeSpawnAtLocation(..., initial_spawn, resulting_y_pos)}：1.12.2 的
 *       {@code WorldEntitySpawner.canCreatureTypeSpawnAtLocation} 需要先有实体类型，无法按
 *       {@link EnumCreatureType} 判定；本端按 R196 逐条重写为 {@link #canSpawnAt} + {@link #canSpawnOn}
 *       —— 含落点 y 回填（{@code state.getBoundingBox().maxY + 0.005}）、脚下方块白名单
 *       （基岩 / 菌丝 / 巨型蘑菇排除，动物仅限草方块，怪物限雪/睡莲/半砖/楼梯/顶面平整实心）；
 *       {@code initial_spawn} 参数本端无对应语义，{@code getCanSpawnHere()} 一律按非初始生成处理；</li>
 *   <li>{@code getSubstituteClassToSpawn} 里的吸血鬼蝙蝠 → 巨型吸血鬼蝙蝠替换由
 *       {@code ICPMMobEvents.onEntityJoinWorld} 在 AMBIENT 生成链承接；
 *       长眠守卫（Longdead 1/6）在 2026-11-10 第八批接入
 *       {@code ICPMMobSpawnSubstitution.substitute}，与主怪物生成路径一致；</li>
 *   <li>{@code world.getStrongholdProximity(playerX,playerZ)} 与 {@code isWithinTournamentArena}
 *       分别属于 R196 的要塞机制与竞技场模式，1.12.2 端尚无对应系统，此处置 0（不影响其它分支）；</li>
 *   <li>{@code tryHangBatFromCeiling}（蝙蝠倒挂）与和平生物分支里「吸血鬼蝙蝠放宽重试次数」
 *       都绑定 R196 自有蝙蝠 AI 状态，1.12.2 原版蝙蝠无这些状态位，本端不启用；</li>
 *   <li>1.12.2 的 {@code EntityLiving.getCanSpawnHere()} 无 {@code initial_spawn} 参数，
 *       一律按「非初始生成」的语义调用。</li>
 * </ul>
 */
public final class ICPMSpawnerAnimals {

    /** R196 {@code :413}：深层（y&lt;60）基础生成率 */
    public static final float RATE_BELOW_60 = 0.1F;

    /** R196 {@code :414}：地表（y≥60）基础生成率 */
    public static final float RATE_AT_60_OR_HIGHER = 0.17F;

    /** R196 {@code :376-378}：非主世界固定生成率修正 */
    public static final float RATE_MODIFIER_OTHER_DIMENSION = 0.25F;

    /** R196 {@code :138}：区块数换算基数（1.12.2 原版用 289） */
    private static final int MOB_COUNT_DIV = 256;

    /** R196 各处使用的分层高度 */
    private static final int SPAWN_SPLIT_Y = 60;

    /** 每世界的三个随机生成状态计数器：[减少, 增加, 停止] */
    private static final Map<World, int[]> RATE_COUNTERS = new WeakHashMap<>();

    /** 每世界的可生成区块窗口：ChunkPos → 是否边缘（true=只占位不生成） */
    private static final Map<World, Map<ChunkPos, Boolean>> ELIGIBLE = new WeakHashMap<>();

    /** 观测计数：[调用次数, 触发深层次数, 触发地表次数, 生成怪物数, 生成和平生物数] */
    private static final long[] STATS = new long[5];

    private ICPMSpawnerAnimals() {
    }

    /**
     * 接管 {@code WorldEntitySpawner.findChunksForSpawning}。
     *
     * @return 本次生成的实体数
     */
    public static int findChunksForSpawning(WorldServer world, boolean spawnHostileMobs, boolean spawnPeacefulMobs) {
        STATS[0]++;
        if (world.playerEntities.isEmpty()) {
            return 0;
        }

        int total = 0;

        // ---- R196 :404-421 怪物：深层 / 地表两条独立概率闸门 ----
        if (spawnHostileMobs) {
            float modifier = calcEffectiveHostileMobSpawningRateModifier(world);
            boolean spawnBelow = world.rand.nextFloat() < RATE_BELOW_60 * modifier;
            boolean spawnAbove = world.rand.nextFloat() < RATE_AT_60_OR_HIGHER * modifier;
            if (spawnBelow || spawnAbove) {
                Map<ChunkPos, Boolean> eligible = eligibleMap(world);
                setEligibleChunksForSpawning(world, eligible, true);
                int baseLimit = EnumCreatureType.MONSTER.getMaxNumberOfCreature() * eligible.size() / MOB_COUNT_DIV;
                int[] counts = countMobs(world);
                if (spawnBelow) {
                    STATS[1]++;
                    total += trySpawningHostileMobs(world, eligible, true, baseLimit, counts);
                }
                if (spawnAbove) {
                    STATS[2]++;
                    total += trySpawningHostileMobs(world, eligible, false, baseLimit, counts);
                }
            }
        }

        // ---- R196 :417-421 和平生物：每 400 tick 一次，动物额外要求蓝月夜 ----
        if (spawnPeacefulMobs && world.getWorldTime() % 400L == 0L) {
            Map<ChunkPos, Boolean> eligible = eligibleMap(world);
            setEligibleChunksForSpawning(world, eligible, false);
            total += trySpawningPeacefulMobs(world, eligible, EnumCreatureType.AMBIENT);
            total += trySpawningPeacefulMobs(world, eligible, EnumCreatureType.WATER_CREATURE);
            // R196 isBlueMoonAnimalSpawningPeriod(world) = isBlueMoon(true)：蓝月夜才补生动物
            if (ICPMMoonPhase.isBlueMoonNight(world)) {
                total += trySpawningPeacefulMobs(world, eligible, EnumCreatureType.CREATURE);
            }
        }

        return total;
    }

    /**
     * R196 {@code SpawnerAnimals.calcEffectiveHostileMobSpawningRateModifier}（{@code :375-402}）。
     */
    public static float calcEffectiveHostileMobSpawningRateModifier(WorldServer world) {
        if (world.provider.getDimension() != 0) {
            return RATE_MODIFIER_OTHER_DIMENSION;
        }
        int[] counters = rateCounters(world);
        float modifier = 1.0F;

        if (counters[0] > 0) {
            --counters[0];
            modifier *= 0.5F;
        } else if (world.rand.nextInt(24000) == 0) {
            counters[0] = world.rand.nextInt(4000) + 1;
        }

        if (counters[1] > 0) {
            --counters[1];
            modifier *= 2.0F;
        } else if (world.rand.nextInt(24000) == 0) {
            counters[1] = world.rand.nextInt(2000);
        }

        if (counters[2] > 0) {
            --counters[2];
            modifier = 0.0F;
        } else if (world.rand.nextInt(24000) == 0) {
            counters[2] = world.rand.nextInt(2000) + world.rand.nextInt(2000);
        }

        if (modifier < 1.0F && (ICPMMoonPhase.isBloodMoon(world) || world.isThundering())) {
            modifier = 1.0F;
        }
        return modifier;
    }

    /**
     * R196 {@code setEligibleChunksForSpawning}（{@code :55-108}）：为每个存活玩家铺 17×17 区块窗口，
     * 内圈（非边缘）可生成，外圈仅占位。
     */
    private static void setEligibleChunksForSpawning(WorldServer world, Map<ChunkPos, Boolean> eligible, boolean forHostileMobs) {
        eligible.clear();
        boolean isDaytime = world.isDaytime();
        boolean isFullMoon = ICPMMoonPhase.isFullMoon(world);
        boolean isBloodMoon = ICPMMoonPhase.isBloodMoon(world);

        for (EntityPlayer player : world.playerEntities) {
            if (player.isDead || player.getHealth() <= 0.0F) {
                continue;
            }

            if (forHostileMobs) {
                int densityLimit;
                if (world.provider.getDimension() == 0) {
                    int footY = MathHelper.floor(player.posY);
                    densityLimit = (int) (8.0F * (1.0F + (float) (64 - footY) / 32.0F));
                    int minimumDensityLimit = 8;
                    if (!isDaytime) {
                        if (isBloodMoon) {
                            minimumDensityLimit = minimumDensityLimit * 3 / 2;
                        } else if (isFullMoon) {
                            minimumDensityLimit = minimumDensityLimit * 5 / 4;
                        }
                    }
                    if (densityLimit < minimumDensityLimit) {
                        densityLimit = minimumDensityLimit;
                    }
                } else {
                    densityLimit = 8;
                }
                // R196 此处还叠加 getStrongholdProximity（要塞邻近度），本端无该机制，按 0 处理。
                AxisAlignedBB box = player.getEntityBoundingBox().grow(32.0D, 8.0D, 32.0D);
                List<Entity> nearbyMobs = world.getEntitiesWithinAABB(Entity.class, box, e -> e instanceof IMob);
                if (nearbyMobs.size() > densityLimit) {
                    continue;
                }
            }

            int chunkX = player.chunkCoordX;
            int chunkZ = player.chunkCoordZ;
            for (int deltaX = -8; deltaX <= 8; ++deltaX) {
                for (int deltaZ = -8; deltaZ <= 8; ++deltaZ) {
                    boolean atEdge = deltaX == -8 || deltaX == 8 || deltaZ == -8 || deltaZ == 8;
                    ChunkPos coord = new ChunkPos(chunkX + deltaX, chunkZ + deltaZ);
                    if (!atEdge) {
                        eligible.put(coord, Boolean.FALSE);
                    } else if (!eligible.containsKey(coord)) {
                        eligible.put(coord, Boolean.TRUE);
                    }
                }
            }
        }
    }

    /**
     * R196 {@code trySpawningHostileMobs}（{@code :135-286}）。
     *
     * @param deepOnly true = 只生成 y&lt;60 的深层段（上限再 ×2）
     */
    private static int trySpawningHostileMobs(WorldServer world, Map<ChunkPos, Boolean> eligible,
                                              boolean deepOnly, int baseLimit, int[] counts) {
        int creatureLimit = deepOnly ? baseLimit * 2 : baseLimit;
        // counts[0] = y<60 的怪物数，counts[1] = y>=60 的怪物数
        if (deepOnly ? counts[0] >= creatureLimit : counts[1] >= creatureLimit) {
            return 0;
        }

        boolean isOverworld = world.provider.getDimension() == 0;
        boolean isDaytime = world.isDaytime();
        boolean isFullMoon = ICPMMoonPhase.isFullMoon(world);
        boolean isNewMoon = ICPMMoonPhase.isNewMoon(world);
        boolean isBloodMoon = ICPMMoonPhase.isBloodMoon(world);
        boolean isBlueMoon = ICPMMoonPhase.isBlueMoon(world);
        boolean isBlueMoonNight = ICPMMoonPhase.isBlueMoonNight(world);
        BlockPos spawnPoint = world.getSpawnPoint();

        int total = 0;
        for (Map.Entry<ChunkPos, Boolean> entry : eligible.entrySet()) {
            if (entry.getValue()) {
                continue;
            }
            ChunkPos coord = entry.getKey();
            BlockPos pos = randomSpawnPoint(world, coord.x, coord.z);
            if (deepOnly && pos.getY() >= SPAWN_SPLIT_Y) {
                pos = randomSpawnPoint(world, coord.x, coord.z);
            }
            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();

            if (isOverworld && y == 63 && world.rand.nextInt(4) > 0
                    && world.getBlockState(new BlockPos(x, y - 1, z)).getBlock() == Blocks.ICE) {
                continue;
            }
            if (world.getClosestPlayer(x + 0.5D, y, z + 0.5D, 48.0D, true) == null && world.rand.nextInt(2) == 0) {
                continue;
            }
            if (deepOnly ? (y >= SPAWN_SPLIT_Y || counts[0] >= creatureLimit)
                    : (y < SPAWN_SPLIT_Y || counts[1] >= creatureLimit)) {
                continue;
            }
            if (!canSpawnAt(world, EnumCreatureType.MONSTER, pos, null)) {
                continue;
            }

            // R196：按 y<60 / y≥60 分别累计本 chunk 已生成数（两段各有独立上限）
            int numSpawnedBelow60 = 0;
            int numSpawnedAt60OrHigher = 0;
            boolean abandonChunk = false;
            for (int group = 0; group < 3 && !abandonChunk; ++group) {
                int px = x;
                int pz = z;
                Biome.SpawnListEntry chosen = null;
                IEntityLivingData livingData = null;
                int attempts = 0;
                int maxAttempts = 4;

                while (attempts < maxAttempts) {
                    px += world.rand.nextInt(6) - world.rand.nextInt(6);
                    pz += world.rand.nextInt(6) - world.rand.nextInt(6);
                    BlockPos candidate = new BlockPos(px, y, pz);
                    double[] resultingY = new double[1];
                    if (!canSpawnAt(world, EnumCreatureType.MONSTER, candidate, resultingY)) {
                        ++attempts;
                        continue;
                    }

                    float fx = px + 0.5F;
                    float fy = (float) resultingY[0];
                    float fz = pz + 0.5F;

                    // R196：玩家周围 24 格内、且该点与上方全黑时，允许「贴脸」生成（8 格外）
                    BlockPos feetPos = new BlockPos(px, MathHelper.floor(fy), pz);
                    boolean canSpawnCloseToPlayer = world.getClosestPlayer(fx, fy, fz, 24.0D, true) != null
                            && world.getLightFor(EnumSkyBlock.BLOCK, feetPos) == 0
                            && world.getLightFor(EnumSkyBlock.BLOCK, feetPos.up()) == 0;
                    if (canSpawnCloseToPlayer) {
                        if (world.getClosestPlayer(fx, fy, fz, 8.0D, false) != null) {
                            ++attempts;
                            continue;
                        }
                    } else if (world.getClosestPlayer(fx, fy, fz, 24.0D, false) != null) {
                        ++attempts;
                        continue;
                    }

                    double dx = fx - spawnPoint.getX();
                    double dy = fy - spawnPoint.getY();
                    double dz = fz - spawnPoint.getZ();
                    if (dx * dx + dy * dy + dz * dz < 576.0D) {
                        ++attempts;
                        continue;
                    }

                    if (chosen == null) {
                        chosen = pickMonster(world, candidate);
                        if (chosen == null) {
                            abandonChunk = true;
                            break;
                        }
                    }

                    // R196：恶魂不允许在玩家 48 格内生成
                    if (chosen.entityClass == EntityGhast.class
                            && world.getClosestPlayer(fx, fy, fz, 48.0D, false) != null) {
                        ++attempts;
                        continue;
                    }

                    // R196 WorldServer.getSuitableCreature (:594-599)：
                    // 爬行者按高度替换成地狱爬行者；夜间露天处 3/4 概率作废本次尝试。
                    Class<? extends EntityLiving> spawnClass =
                            name.icpm.feature.mob.ICPMMobSpawnSubstitution.substitute(
                                    world, chosen.entityClass, px, MathHelper.floor(fy), pz);
                    if (spawnClass == null) {
                        ++attempts;
                        continue;
                    }

                    EntityLiving entity;
                    try {
                        entity = spawnClass == chosen.entityClass
                                ? chosen.newInstance(world)
                                : spawnClass.getConstructor(World.class).newInstance(world);
                    } catch (Exception e) {
                        return total;
                    }

                    // R196：相位蜘蛛在主世界放宽重试次数到 64（以 4 为基数，实体类型确定后再抬）
                    if (isOverworld && entity instanceof EntityPhaseSpider) {
                        maxAttempts = 64;
                    }

                    entity.setLocationAndAngles(fx, fy, fz, world.rand.nextFloat() * 360.0F, 0.0F);

                    // R196：蓝月夜的天空亮度>0 处直接放弃（蓝月夜怪物只在全暗处生成）
                    if (isOverworld && isBlueMoonNight
                            && world.getLightFor(EnumSkyBlock.SKY,
                                    new BlockPos(px, MathHelper.floor(fy + entity.getEyeHeight()), pz)) > 0) {
                        ++attempts;
                        continue;
                    }

                    boolean canSpawnHere = entity.getCanSpawnHere();
                    if (entity.width >= 1.0F) {
                        // R196：宽实体依次尝试 ±0.5 的四个偏移
                        if (!canSpawnHere) {
                            entity.setLocationAndAngles(fx - 0.5F, fy, fz, world.rand.nextFloat() * 360.0F, 0.0F);
                            canSpawnHere = entity.getCanSpawnHere();
                        }
                        if (!canSpawnHere) {
                            entity.setLocationAndAngles(fx + 0.5F, fy, fz, world.rand.nextFloat() * 360.0F, 0.0F);
                            canSpawnHere = entity.getCanSpawnHere();
                        }
                        if (!canSpawnHere) {
                            entity.setLocationAndAngles(fx, fy, fz - 0.5F, world.rand.nextFloat() * 360.0F, 0.0F);
                            canSpawnHere = entity.getCanSpawnHere();
                        }
                        if (!canSpawnHere) {
                            entity.setLocationAndAngles(fx, fy, fz + 0.5F, world.rand.nextFloat() * 360.0F, 0.0F);
                            canSpawnHere = entity.getCanSpawnHere();
                        }
                    }
                    if (!canSpawnHere) {
                        ++attempts;
                        continue;
                    }

                    BlockPos entityPos = new BlockPos(entity);
                    if (isDaytime) {
                        // R196：白天露天不生成亡灵（整块放弃，continue block2）
                        if (isUndead(entity) && world.canSeeSky(entityPos)) {
                            abandonChunk = true;
                            break;
                        }
                    } else {
                        // R196：夜间露天生成要过月相骰
                        int chance = isBlueMoon ? 54 : (isBloodMoon ? 2 : (isFullMoon ? 3 : (isNewMoon ? 6 : 4)));
                        if (world.rand.nextInt(chance) != 0 && world.canSeeSky(entityPos)) {
                            abandonChunk = true;
                            break;
                        }
                    }

                    livingData = entity.onInitialSpawn(world.getDifficultyForLocation(entityPos), livingData);
                    world.spawnEntity(entity);
                    ++total;
                    ++counts[y < SPAWN_SPLIT_Y ? 0 : 1];
                    STATS[3]++;

                    // R196：两段分别计数，任一段达到 getMaxSpawnedInChunk 即放弃本 chunk
                    if (y < SPAWN_SPLIT_Y) {
                        if (++numSpawnedBelow60 >= entity.getMaxSpawnedInChunk()) {
                            abandonChunk = true;
                            break;
                        }
                    } else if (++numSpawnedAt60OrHigher >= entity.getMaxSpawnedInChunk()) {
                        abandonChunk = true;
                        break;
                    }
                    ++attempts;
                }
            }
        }
        return total;
    }

    /**
     * R196 {@code trySpawningPeacefulMobs}（{@code :296-373}）。
     */
    private static int trySpawningPeacefulMobs(WorldServer world, Map<ChunkPos, Boolean> eligible, EnumCreatureType type) {
        int creatureLimit = type.getMaxNumberOfCreature() * eligible.size() / MOB_COUNT_DIV;
        if (world.countEntities(type.getCreatureClass()) >= creatureLimit) {
            return 0;
        }

        BlockPos spawnPoint = world.getSpawnPoint();
        int total = 0;
        for (Map.Entry<ChunkPos, Boolean> entry : eligible.entrySet()) {
            if (entry.getValue()) {
                continue;
            }
            ChunkPos coord = entry.getKey();
            BlockPos pos = randomSpawnPoint(world, coord.x, coord.z);
            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();
            if (!canSpawnAt(world, type, pos, null)) {
                continue;
            }

            int numSpawned = 0;
            boolean abandonChunk = false;
            for (int group = 0; group < 3 && !abandonChunk; ++group) {
                int px = x;
                int pz = z;
                Biome.SpawnListEntry chosen = null;
                IEntityLivingData livingData = null;
                int attempts = 0;
                int maxAttempts = 4;

                while (attempts < maxAttempts) {
                    px += world.rand.nextInt(6) - world.rand.nextInt(6);
                    pz += world.rand.nextInt(6) - world.rand.nextInt(6);
                    BlockPos candidate = new BlockPos(px, y, pz);
                    double[] resultingY = new double[1];
                    if (!canSpawnAt(world, type, candidate, resultingY)) {
                        ++attempts;
                        continue;
                    }

                    float fx = px + 0.5F;
                    float fy = (float) resultingY[0];
                    float fz = pz + 0.5F;
                    if (world.getClosestPlayer(fx, fy, fz, 24.0D, false) != null) {
                        ++attempts;
                        continue;
                    }

                    double dx = fx - spawnPoint.getX();
                    double dy = fy - spawnPoint.getY();
                    double dz = fz - spawnPoint.getZ();
                    if (dx * dx + dy * dy + dz * dz < 576.0D) {
                        ++attempts;
                        continue;
                    }

                    if (chosen == null) {
                        chosen = pickCreature(world, candidate, type);
                        if (chosen == null) {
                            abandonChunk = true;
                            break;
                        }
                    }

                    EntityLiving entity;
                    try {
                        entity = chosen.newInstance(world);
                    } catch (Exception e) {
                        return total;
                    }

                    entity.setLocationAndAngles(fx, fy, fz, world.rand.nextFloat() * 360.0F, 0.0F);
                    // R196 传的是 getCanSpawnHere(creature_type != animal || !蓝月动物期)，该 boolean 是
                    // 「initial_spawn」语义；1.12.2 的 getCanSpawnHere() 无此参数，按非初始生成处理。
                    if (!entity.getCanSpawnHere()) {
                        ++attempts;
                        continue;
                    }

                    livingData = entity.onInitialSpawn(world.getDifficultyForLocation(new BlockPos(entity)), livingData);
                    world.spawnEntity(entity);
                    ++total;
                    STATS[4]++;

                    if (++numSpawned >= entity.getMaxSpawnedInChunk()) {
                        abandonChunk = true;
                        break;
                    }
                    ++attempts;
                }
            }
        }
        return total;
    }

    /**
     * R196 {@code getRandomSpawningPointInChunk}（{@code :51-58}）：
     * 区块内随机 x/z，y 上限取 {@code chunk.getTopFilledSegment() + 16}（区块未加载时退回世界高度）。
     */
    private static BlockPos randomSpawnPoint(World world, int chunkX, int chunkZ) {
        int x = chunkX * 16 + world.rand.nextInt(16);
        int z = chunkZ * 16 + world.rand.nextInt(16);
        int height;
        if (world.isBlockLoaded(new BlockPos(x, 0, z))) {
            height = world.getChunk(chunkX, chunkZ).getTopFilledSegment() + 16;
        } else {
            height = world.provider.getActualHeight();
        }
        if (height <= 0) {
            height = world.provider.getActualHeight();
        }
        int y = world.rand.nextInt(height);
        return new BlockPos(x, y, z);
    }

    /**
     * R196 {@code canCreatureTypeSpawnAtLocation}（{@code :457-511}）+ {@code canCreatureTypeSpawnOn}
     * （{@code :441-456}）的 1.12.2 等价实现。
     *
     * <p>要点：R196 的 {@code resulting_y_pos} 不是摆设 —— 当落点本身是雪层 / 睡莲 / 半砖 / 楼梯等
     * 非整方块时，实体站在<b>该方块顶面</b>（{@code y + maxY + 0.005}），否则站在<b>下方方块顶面</b>
     * （{@code (y-1) + maxY + 0.005}）。1.12.2 用 {@code state.getBoundingBox(...).maxY} 复现同一语义。</p>
     *
     * @param outY 长度 ≥1 时可回填真实站立 y；传 {@code null} 表示只判可生成性
     */
    private static boolean canSpawnAt(World world, EnumCreatureType type, BlockPos pos, double[] outY) {
        if (outY != null) {
            outY[0] = pos.getY();
        }
        if (pos.getY() < 1) {
            return false;
        }
        IBlockState at = world.getBlockState(pos);
        // R196 Block.isAlwaysSolidStandardFormCube：实心标准方块（不透明满方块）不能作为落点
        if (at.isFullCube() && at.isOpaqueCube()) {
            return false;
        }
        Material atMaterial = at.getMaterial();
        if (atMaterial == Material.LAVA) {
            return false;
        }
        if (type == EnumCreatureType.WATER_CREATURE) {
            if (atMaterial != Material.WATER) {
                return false;
            }
            return outY == null || world.getBlockState(pos.down()).getMaterial() == Material.WATER;
        }
        if (type == EnumCreatureType.AMBIENT) {
            return atMaterial == Material.AIR;
        }
        Block atBlock = at.getBlock();
        if (atMaterial.isSolid() || atBlock == Blocks.SNOW_LAYER || atBlock == Blocks.WATERLILY) {
            // 落点本身是可站立方块：站在它顶面
            if (outY == null) {
                return true;
            }
            AxisAlignedBB box = at.getBoundingBox(world, pos);
            outY[0] = pos.getY() + box.maxY + 0.005D;
            if (atBlock == Blocks.SNOW_LAYER) {
                return canSpawnOn(type, world.getBlockState(pos.down()));
            }
            return canSpawnOn(type, at);
        }
        IBlockState under = world.getBlockState(pos.down());
        Block underBlock = under.getBlock();
        if (!under.getMaterial().isSolid() && underBlock != Blocks.SNOW_LAYER && underBlock != Blocks.WATERLILY) {
            return false;
        }
        if (outY == null) {
            return true;
        }
        AxisAlignedBB underBox = under.getBoundingBox(world, pos.down());
        outY[0] = pos.down().getY() + underBox.maxY + 0.005D;
        return canSpawnOn(type, under);
    }

    /** R196 {@code canCreatureTypeSpawnOn}（{@code :441-456}）：脚下方块的材质 / 类别白名单。 */
    private static boolean canSpawnOn(EnumCreatureType type, IBlockState state) {
        if (type == EnumCreatureType.AMBIENT) {
            return true;
        }
        if (state == null) {
            return false;
        }
        if (state.getMaterial() == Material.WATER) {
            return type == EnumCreatureType.WATER_CREATURE;
        }
        Block block = state.getBlock();
        // R196：基岩 / 核心石 / 菌丝体 / 巨型蘑菇块之上不生成（核心石 mantleOrCore 本端无此方块）
        if (block == Blocks.BEDROCK || block == Blocks.MYCELIUM || block instanceof BlockHugeMushroom) {
            return false;
        }
        if (type == EnumCreatureType.CREATURE) {
            // R196：和平动物只生成在草方块上
            return block == Blocks.GRASS;
        }
        return block == Blocks.SNOW_LAYER || block == Blocks.WATERLILY
                || block instanceof BlockSlab || block instanceof BlockStairs || state.isTopSolid();
    }

    /** 群系生成表加权抽取（R196 {@code world.getSuitableCreature} 的等价实现）。 */
    private static Biome.SpawnListEntry pickMonster(World world, BlockPos pos) {
        return pickCreature(world, pos, EnumCreatureType.MONSTER);
    }

    private static Biome.SpawnListEntry pickCreature(World world, BlockPos pos, EnumCreatureType type) {
        List<Biome.SpawnListEntry> list = world.getBiome(pos).getSpawnableList(type);
        if (list == null || list.isEmpty()) {
            return null;
        }
        return WeightedRandom.getRandomItem(world.rand, list);
    }

    /** R196 {@code World.countMobs}（{@code World.java:3897-3911}）：返回 [y&lt;60 数, y≥60 数]。 */
    private static int[] countMobs(World world) {
        int below = 0;
        int above = 0;
        for (Entity entity : world.loadedEntityList) {
            if (!(entity instanceof IMob)) {
                continue;
            }
            if (entity.posY < SPAWN_SPLIT_Y) {
                ++below;
            } else {
                ++above;
            }
        }
        return new int[]{below, above};
    }

    private static boolean isUndead(EntityLiving entity) {
        return entity.getCreatureAttribute() == EnumCreatureAttribute.UNDEAD;
    }

    private static Map<ChunkPos, Boolean> eligibleMap(World world) {
        Map<ChunkPos, Boolean> map = ELIGIBLE.get(world);
        if (map == null) {
            map = new java.util.HashMap<>();
            ELIGIBLE.put(world, map);
        }
        return map;
    }

    private static int[] rateCounters(World world) {
        int[] counters = RATE_COUNTERS.get(world);
        if (counters == null) {
            counters = new int[3];
            RATE_COUNTERS.put(world, counters);
        }
        return counters;
    }

    /** 观测用：调用次数 / 深层触发 / 地表触发 / 生成怪物数 / 生成和平生物数。 */
    public static String statsLine() {
        return "spawner calls=" + STATS[0] + " deep=" + STATS[1] + " surface=" + STATS[2]
                + " hostile=" + STATS[3] + " peaceful=" + STATS[4];
    }

    public static long stat(int index) {
        return index >= 0 && index < STATS.length ? STATS[index] : -1L;
    }
}
