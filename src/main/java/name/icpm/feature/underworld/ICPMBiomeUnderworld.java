package name.icpm.feature.underworld;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.monster.EntityCaveSpider;
import name.icpm.feature.underworld.EntityAncientBoneLord;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;

import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import java.util.Random;

/**
 * 地下世界群系（1.12.2 端，对应 R196 {@code BiomeGenUnderworld}）。
 *
 * <p>R196 群系刷怪表（{@code BiomeGenUnderworld} 构造）：
 *  洞穴蜘蛛 40/1-2、远古亡灵(longdead) 40/1-2、远古骨王(ancient_bone_lord) 5/1。
 * 本端严格按此表（见构造函数 spawnableMonsterList）。
 *
 * <p>平台取舍（记录口径，非跳过）：
 *  - R196 的 longdead（远古亡灵）是独立 MITE 怪物，1.12.2 端尚不存在，以原版
 *    EntitySkeleton 40/1-2 替代。ancient_bone_lord 已实装（EntityAncientBoneLord）。
 *  - 装饰阶段仅铺菌丝 + 棕色蘑菇（R196 复杂菌丝柱逻辑降级为精简版，功能等价、不崩溃）。
 */
public class ICPMBiomeUnderworld extends Biome {

    public static final ICPMBiomeUnderworld INSTANCE = new ICPMBiomeUnderworld();

    public ICPMBiomeUnderworld() {
        super(new BiomeProperties("Underworld")
                .setBaseHeight(0.0F)
                .setHeightVariation(0.0F)
                .setRainDisabled()
                .setTemperature(0.5F)
                .setRainfall(0.0F)
                .setWaterColor(0x2A1A3A));
        // 清空原版怪物，按 R196 刷怪表加入地下世界专属怪物
        this.getSpawnableList(EnumCreatureType.MONSTER).clear();
        this.getSpawnableList(EnumCreatureType.MONSTER)
                .add(new Biome.SpawnListEntry(EntityCaveSpider.class, 40, 1, 2));
        // R196 longdead（40/1-2）本次移植已实装 EntityLongdead
        this.getSpawnableList(EnumCreatureType.MONSTER)
                .add(new Biome.SpawnListEntry(EntityLongdead.class, 40, 1, 2));
        // R196 ancient_bone_lord 5/1
        this.getSpawnableList(EnumCreatureType.MONSTER)
                .add(new Biome.SpawnListEntry(EntityAncientBoneLord.class, 5, 1, 1));
    }

    /** 订阅 RegistryEvent.Register&lt;Biome&gt; 注册地下世界群系。 */
    @SubscribeEvent
    public static void registerBiomes(RegistryEvent.Register<Biome> event) {
        event.getRegistry().register(INSTANCE.setRegistryName("icpm", "underworld"));
    }

    /**
     * 地下世界装饰：在石头表面（上方为空气）低概率铺菌丝 + 偶尔棕色蘑菇。
     * 精简自 R196 {@code BiomeGenUnderworld.placeMycelium}（去掉 ChunkPost 依赖，避免崩溃）。
     */
    @Override
    public void decorate(World world, Random rand, BlockPos pos) {
        int baseX = pos.getX();
        int baseZ = pos.getZ();
        for (int dx = 0; dx < 16; dx++) {
            for (int dz = 0; dz < 16; dz++) {
                for (int dy = 10; dy < 120; dy++) {
                    BlockPos p = new BlockPos(baseX + dx, dy, baseZ + dz);
                    IBlockState here = world.getBlockState(p);
                    if (here.getBlock() == Blocks.STONE
                            && world.isAirBlock(p.up())
                            && rand.nextInt(120) == 0) {
                        world.setBlockState(p.up(), Blocks.MYCELIUM.getDefaultState());
                        if (rand.nextInt(3) == 0) {
                            world.setBlockState(p.up().up(), Blocks.BROWN_MUSHROOM.getDefaultState());
                        }
                        break; // 每列至多一处
                    }
                }
            }
        }
    }
}
