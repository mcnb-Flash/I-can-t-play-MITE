package name.icpm.feature.underworld;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.DimensionType;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.biome.BiomeProviderSingle;
import net.minecraft.world.gen.IChunkGenerator;

/**
 * 地下世界维度提供器（1.12.2 端，对应 R196 {@code WorldProviderUnderworld}，维度 ID -2）。
 *
 * <p>R196 行为：
 *  - 维度名 "Underworld"，使用单群系 {@code BiomeGenUnderworld}；
 *  - 雾色随世界天数（{@code dayOfWorld % 32} 距峰值 16 的灰度）变化；
 *  - 恒定天角 0.5（永远正午），不可重生，坐标不可生成出生点，{@code doesXZShowFog=false}；
 *  - {@code isSurfaceWorld()=false}、无天光（{@code hasSkyLight=false}）。
 */
public class ICPMWorldProviderUnderworld extends WorldProvider {

    @Override
    protected void init() {
        this.hasSkyLight = false;
        this.nether = false;
        // 1.12.2：单群系地下世界（对应 R196 WorldChunkManagerHell(underworld)）
        this.biomeProvider = new BiomeProviderSingle(ICPMBiomeUnderworld.INSTANCE);
    }

    @Override
    public IChunkGenerator createChunkGenerator() {
        return new ICPMChunkGeneratorUnderworld(this.world, this.world.getSeed());
    }

    @Override
    public DimensionType getDimensionType() {
        return ICPMUnderworldDimension.DIMENSION_TYPE;
    }

    @Override
    public boolean canCoordinateBeSpawn(int x, int z) {
        return false;
    }

    @Override
    public float calculateCelestialAngle(long worldTime, float partialTicks) {
        return 0.5f;
    }

    @Override
    public boolean canRespawnHere() {
        return false;
    }

    @Override
    public boolean doesXZShowFog(int x, int z) {
        return false;
    }

    @Override
    public boolean isSurfaceWorld() {
        return false;
    }

    @Override
    public String getSaveFolder() {
        return "DIM-2";
    }

    /**
     * 雾色：灰度 = |(day % 32) - 16| × 0.004（R196 灰度雾实现）。
     * 1.12.2 无 {@code getDayOfWorld()}，改用世界时间 / 24000 推算日序号。
     */
    @Override
    public Vec3d getFogColor(float p_76562_1_, float p_76562_2_) {
        long day = this.world.getWorldTime() / 24000L;
        int phase = (int) (day % 32L);
        int dist = Math.abs(phase - 16);
        float g = dist * 0.004f;
        return new Vec3d(g, g, g);
    }
}
