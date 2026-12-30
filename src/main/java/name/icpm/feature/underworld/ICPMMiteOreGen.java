package name.icpm.feature.underworld;

import net.minecraft.block.state.IBlockState;
import net.minecraft.block.state.pattern.BlockMatcher;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenMinable;

import name.icpm.feature.copper.ICPMCopperBlocks;

import java.util.Random;

/**
 * MITE 矿石生成（1.12.2 端，R196 1.6.4 原值）。
 *
 * <p>数值严格取自 R196 {@code BiomeDecorator.generateOres()} / {@code genMinable()}：
 * <ul>
 *   <li>主世界（overworld）MITE 矿：copper 40×6 / silver 10×6 / mithril 10×3</li>
 *   <li>地下世界（underworld）：copper 40×6 / silver 10×6 / gold 20×4 / iron 60×6 /
 *       mithril 10×3 / adamantium 5×3 / redstone 10×5 / diamond 5×3 / lapis 5×3</li>
 *   <li>地下世界深层区域（R196 {@code underworld_y_offset != 0}）：所有频率 ×8，
 *       adamantium 再 ×2（即 ×16），并额外生成 silverfish 50×8</li>
 * </ul>
 *
 * <p>1/10 放置概率：R196 的 {@code genMinable} 在 while 循环里用
 * {@code if (randomGenerator.nextInt(10) != 0) continue;} 限制实际放置概率。
 * 这里用同样的 {@code rand.nextInt(10)} 闸门复刻有效密度（例如 copper 40 次尝试≈4 条矿脉）。
 *
 * <p>全部使用正数随机矿脉高度（{@code VEIN_MIN_Y..VEIN_MAX_Y}），绝无负 Y / 深板岩层。
 */
public final class ICPMMiteOreGen {

    /** 矿脉高度范围（石头层，正数）。 */
    private static final int VEIN_MIN_Y = 8;
    private static final int VEIN_MAX_Y = 120;

    private ICPMMiteOreGen() {
    }

    /**
     * 放置一类矿脉。
     *
     * @param attempts 尝试次数（R196 频率 × 深层区域倍数）；约 1/10 实际放置
     * @param size     单脉大小（R196 WorldGenMinable 第二参）
     */
    private static void vein(World world, Random rand, int chunkX, int chunkZ,
                             IBlockState ore, int size, int attempts) {
        WorldGenMinable gen = new WorldGenMinable(ore, size, BlockMatcher.forBlock(Blocks.STONE));
        for (int i = 0; i < attempts; i++) {
            if (rand.nextInt(10) != 0) {
                continue; // 复刻 R196 genMinable 的 1/10 放置闸门
            }
            int x = chunkX * 16 + rand.nextInt(16);
            int y = VEIN_MIN_Y + rand.nextInt(VEIN_MAX_Y - VEIN_MIN_Y);
            int z = chunkZ * 16 + rand.nextInt(16);
            gen.generate(world, rand, new BlockPos(x, y, z));
        }
    }

    /** 主世界生成 copper/silver/mithril（R196 主世界 MITE 矿原值）。 */
    public static void generateOverworld(Random rand, World world, int chunkX, int chunkZ) {
        vein(world, rand, chunkX, chunkZ, ICPMCopperBlocks.COPPER_ORE.getDefaultState(), 6, 40);
        vein(world, rand, chunkX, chunkZ, ICPMMiteOreBlocks.SILVER_ORE.getDefaultState(), 6, 10);
        vein(world, rand, chunkX, chunkZ, ICPMMiteOreBlocks.MITHRIL_ORE.getDefaultState(), 3, 10);
    }

    /**
     * 地下世界生成全部 MITE 矿 + 原版金/铁/红石/钻石/青金石。
     *
     * @param deep 是否深层区域（对应 R196 {@code underworld_y_offset != 0}）：
     *             所有频率 ×8，adamantium ×16，额外 silverfish 50×8
     */
    public static void generateUnderworld(Random rand, World world, int chunkX, int chunkZ, boolean deep) {
        int m = deep ? 8 : 1;          // R196 深层区域通用 ×8
        int adam = deep ? 16 : 1;      // adamantium ×8 再 ×2
        vein(world, rand, chunkX, chunkZ, ICPMCopperBlocks.COPPER_ORE.getDefaultState(), 6, 40 * m);
        vein(world, rand, chunkX, chunkZ, ICPMMiteOreBlocks.SILVER_ORE.getDefaultState(), 6, 10 * m);
        vein(world, rand, chunkX, chunkZ, Blocks.GOLD_ORE.getDefaultState(), 4, 20 * m);
        vein(world, rand, chunkX, chunkZ, Blocks.IRON_ORE.getDefaultState(), 6, 60 * m);
        vein(world, rand, chunkX, chunkZ, ICPMMiteOreBlocks.MITHRIL_ORE.getDefaultState(), 3, 10 * m);
        vein(world, rand, chunkX, chunkZ, ICPMMiteOreBlocks.ADAMANTIUM_ORE.getDefaultState(), 3, 5 * adam);
        vein(world, rand, chunkX, chunkZ, Blocks.REDSTONE_ORE.getDefaultState(), 5, 10 * m);
        vein(world, rand, chunkX, chunkZ, Blocks.DIAMOND_ORE.getDefaultState(), 3, 5 * m);
        vein(world, rand, chunkX, chunkZ, Blocks.LAPIS_ORE.getDefaultState(), 3, 5 * m);
        if (deep) {
            vein(world, rand, chunkX, chunkZ, Blocks.MONSTER_EGG.getDefaultState(), 3, 50 * m);
        }
    }
}
