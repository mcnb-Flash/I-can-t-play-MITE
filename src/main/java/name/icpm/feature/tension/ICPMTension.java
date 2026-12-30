package name.icpm.feature.tension;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumDifficulty;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

/**
 * ICPM 张力（Tension）体系 —— R196「区域威胁度」移植（1.12.2 端）。
 *
 * <p><b>R196 判决源</b>（1.6.4-MITE decompile，唯一权威）：
 * <ul>
 *   <li>{@code World.getLocationTensionFactor(double,double,double)}（World.java:4644-4646）：
 *       {@code return getTensionFactorForBlock(floor(x), floor(y), floor(z));}</li>
 *   <li>{@code World.getTensionFactorForBlock(int,int,int)}（World.java:4648-4662）——
 *       <b>本类逐行对应此方法</b>：
 *       <pre>
 *         float var4 = 0.0f;
 *         boolean var5 = (this.difficultySetting == 3);            // 困难
 *         if (this.blockExists(x, y, z)) {
 *             float var6 = this.getCurrentMoonPhaseFactor();
 *             var4 += clamp(getChunkFromBlockCoords(x, z).inhabitedTime / 3600000.0f, 0, 1)
 *                    * (var5 ? 1.0f : 0.75f);
 *             var4 += var6 * 0.25f;
 *         }
 *         if (this.difficultySetting < 2) {
 *             var4 *= (float)this.difficultySetting / 2.0f;         // 和平×0 / 简单×0.5
 *         }
 *         return clamp(var4, 0, var5 ? 1.5f : 1.0f);
 *       </pre></li>
 *   <li>{@code World.getCurrentMoonPhaseFactor()}（World.java:2043-2045）：
 *       {@code return WorldProvider.moonPhaseFactors[provider.getMoonPhase(totalWorldTime)];}</li>
 *   <li>{@code WorldProvider.moonPhaseFactors}（WorldProvider.java:28）：
 *       {@code {1.0f, 0.75f, 0.5f, 0.25f, 0.0f, 0.25f, 0.5f, 0.75f}}（8 相位，月满→月新）</li>
 *   <li>{@code WorldProvider.getMoonPhase(long)}（WorldProvider.java）：
 *       {@code return (int)(par1 / 24000L + 1L) % 8;}</li>
 *   <li>{@code World.blockExists(int,int,int)}（World.java）：
 *       {@code par2 >= 0 && par2 < 256 ? chunkExists(par1 >> 4, par3 >> 4) : false}</li>
 * </ul>
 *
 * <p><b>1.12.2 平台差异（已逐条实测，非猜测）</b>：
 * <ol>
 *   <li><b>月相索引差一个相位</b>：R196 {@code WorldProvider.getMoonPhase} = {@code (t/24000 + 1) % 8}；
 *       1.12.2 原版 {@code WorldProvider.getMoonPhase(long)} 字节码实测为
 *       {@code (t/24000 + 8) % 8} —— <b>与 R196 差 1</b>。故本类<b>不</b>调用原版
 *       {@code getMoonPhase()}，而按 R196 口径自算 {@code (t/24000 + 1) % 8}。</li>
 *   <li><b>月相因子表完全一致</b>：1.12.2 {@code WorldProvider.MOON_PHASE_FACTORS} 字节码实测值
 *       = {@code {1.0, 0.75, 0.5, 0.25, 0.0, 0.25, 0.5, 0.75}}，与 R196 {@code moonPhaseFactors}
 *       逐值相同 → 直接复用原版表，不自建。</li>
 *   <li><b>区块居住时间</b>：R196 {@code chunk.inhabitedTime}；1.12.2 同样有
 *       {@code Chunk.getInhabitedTime()}（javap 实测存在）→ 语义一致。</li>
 *   <li><b>区块取用方式</b>：R196 用 {@code getChunkFromBlockCoords}（会强制加载/生成区块）。
 *       1.12.2 端<b>不</b>这么做：本方法在怪物生成路径上被调用，强制生成区块会自锁
 *       （同 1.20.1 / 1.21.11 两树的口径），故改用
 *       {@code IChunkProvider.getLoadedChunk(x>>4, z>>4)} —— 只读已加载区块，
 *       未加载时返回 0（等价于「全新区块张力 0」），不触发生成。</li>
 *   <li><b>难度取用</b>：R196 用 {@code this.difficultySetting}（int 0..3）；
 *       1.12.2 用 {@code World.getDifficulty()} 返回 {@link EnumDifficulty}
 *       （PEACEFUL=0 / EASY=1 / NORMAL=2 / HARD=3，ordinal 与 R196 的
 *       {@code difficultySetting} 数值一一对应）→ 可直接比大小。</li>
 * </ol>
 *
 * <p><b>张力值的下游用途</b>（R196 全部 4 个消费点，本树逐一对应）：
 * <ol>
 *   <li>{@code EntityLiving.addRandomArmor()}：随机护甲概率 = {@code 0.15 × 张力}；</li>
 *   <li>{@code EntityLiving.enchantEquipment(ItemStack)}：随机附魔概率 = {@code 0.1 × 张力}，
 *       附魔等级 = {@code (int)(5 + 张力 × rand.nextInt(18))}；</li>
 *   <li>{@code EntitySpider.onSpawnWithEgg()}：困难难度下随机药水概率 = {@code 0.1 × 张力}；</li>
 *   <li>{@code EntityZombie.onSpawnWithEgg()}：僵尸首领概率 = {@code 张力 × 0.05}，
 *       首领额外加 maxHealth / 击退抗性。</li>
 * </ol>
 */
public final class ICPMTension {

    /** R196 {@code WorldProvider.moonPhaseFactors}：8 相位月相亮度因子（1.12.2 原生表同值，见类注释） */
    private static final float[] MOON_PHASE_FACTORS = {
            1.0f, 0.75f, 0.5f, 0.25f, 0.0f, 0.25f, 0.5f, 0.75f
    };

    /** R196：居住时间满值 = 3,600,000 tick（50 小时），用于把 inhabitedTime 归一到 0..1 */
    public static final long INHABITED_FULL = 3600000L;

    /** R196：非困难难度的居住时间权重 */
    private static final float NON_HARD_LOCALITY_WEIGHT = 0.75f;

    /** R196：困难难度的居住时间权重 */
    private static final float HARD_LOCALITY_WEIGHT = 1.0f;

    /** R196：月相因子的权重（居住时间占 0.75/1.0，月相固定占 0.25） */
    private static final float MOON_WEIGHT = 0.25f;

    /** R196：困难难度下张力上限 */
    private static final float HARD_CAP = 1.5f;

    /** R196：非困难难度下张力上限 */
    private static final float NORMAL_CAP = 1.0f;

    private ICPMTension() {
    }

    /**
     * R196 {@code World.getLocationTensionFactor(double,double,double)}：按实体坐标取张力。
     *
     * @param world 世界
     * @param entity 实体（取其当前位置）
     * @return 张力值（0 ~ 1.5）
     */
    public static float getTension(World world, Entity entity) {
        if (world == null || entity == null) {
            return 0.0f;
        }
        return getTension(world, entity.posX, entity.posY, entity.posZ);
    }

    /**
     * R196 {@code World.getLocationTensionFactor(double,double,double)}：按坐标取张力。
     *
     * @param world 世界
     * @param x 坐标 X
     * @param y 坐标 Y
     * @param z 坐标 Z
     * @return 张力值（0 ~ 1.5）
     */
    public static float getTension(World world, double x, double y, double z) {
        if (world == null) {
            return 0.0f;
        }
        return getTensionForBlock(world,
                net.minecraft.util.math.MathHelper.floor(x),
                net.minecraft.util.math.MathHelper.floor(y),
                net.minecraft.util.math.MathHelper.floor(z));
    }

    /**
     * R196 {@code World.getTensionFactorForBlock(int,int,int)} —— <b>本移植的核心方法，逐行对应 R196</b>。
     *
     * @param world 世界
     * @param x 方块 X
     * @param y 方块 Y
     * @param z 方块 Z
     * @return 张力值（0 ~ 1.5）
     */
    public static float getTensionForBlock(World world, int x, int y, int z) {
        if (world == null) {
            return 0.0f;
        }
        float tension = 0.0f;
        boolean hard = world.getDifficulty() == EnumDifficulty.HARD;

        // R196: if (this.blockExists(x, y, z))
        //   1.12.2: y 必须在 0..255（1.12.2 世界高度上限 256），且所在区块必须已加载
        if (y >= 0 && y < 256) {
            Chunk chunk = getLoadedChunk(world, x, z);
            if (chunk != null) {
                // R196: var6 = getCurrentMoonPhaseFactor()
                float moonFactor = getCurrentMoonPhaseFactor(world);
                // R196: clamp(inhabitedTime / 3600000.0f, 0, 1) * (hard ? 1.0 : 0.75)
                float locality = clamp((float) chunk.getInhabitedTime() / (float) INHABITED_FULL, 0.0f, 1.0f);
                tension += locality * (hard ? HARD_LOCALITY_WEIGHT : NON_HARD_LOCALITY_WEIGHT);
                // R196: var4 += var6 * 0.25f
                tension += moonFactor * MOON_WEIGHT;
            }
        }

        // R196: if (this.difficultySetting < 2) var4 *= difficultySetting / 2.0f
        //   1.12.2: EnumDifficulty 数值与 R196 difficultySetting 一致（0=和平 1=简单 2=普通 3=困难）
        int difficulty = world.getDifficulty().getId();
        if (difficulty < 2) {
            tension *= (float) difficulty / 2.0f;
        }

        // R196: return clamp(var4, 0, hard ? 1.5 : 1.0)
        return clamp(tension, 0.0f, hard ? HARD_CAP : NORMAL_CAP);
    }

    /**
     * R196 {@code World.getCurrentMoonPhaseFactor()}。
     *
     * <p><b>平台差异</b>：1.12.2 原版 {@code WorldProvider.getMoonPhase(long)} 实测为
     * {@code (t/24000 + 8) % 8}，R196 为 {@code (t/24000 + 1) % 8} —— <b>差一个相位</b>。
     * 故此处按 <b>R196 口径</b>自算相位索引，再查原版同值的月相因子表。
     */
    public static float getCurrentMoonPhaseFactor(World world) {
        int phase = getMoonPhaseR196(world.getTotalWorldTime());
        return MOON_PHASE_FACTORS[phase];
    }

    /**
     * R196 {@code WorldProvider.getMoonPhase(long)} 口径：{@code (t / 24000 + 1) % 8}。
     *
     * <p>与 1.12.2 原版 {@code WorldProvider.getMoonPhase(long)}（{@code (t/24000 + 8) % 8}）<b>差 1</b>，
     * 故不复用原版（见类注释「平台差异」第 1 条）。
     */
    public static int getMoonPhaseR196(long totalWorldTime) {
        return (int) ((totalWorldTime / 24000L + 1L) % 8L);
    }

    /**
     * 只取已加载的区块（<b>不</b>触发加载/生成，避免生成路径自锁）。
     *
     * <p>平台口径：R196 用 {@code getChunkFromBlockCoords}（强制加载）；1.12.2 端按
     * 1.20.1 / 1.21.11 两树同款做法改用 {@code getLoadedChunk}，未加载时返回 {@code null}
     * → 张力贡献 0（等价全新区块），并已记入类注释。
     */
    private static Chunk getLoadedChunk(World world, int x, int z) {
        try {
            return world.getChunkProvider().getLoadedChunk(x >> 4, z >> 4);
        } catch (Exception ignored) {
            return null;
        }
    }

    /** R196 {@code MathHelper.clamp_float} */
    private static float clamp(float v, float min, float max) {
        return v < min ? min : (v > max ? max : v);
    }
}
