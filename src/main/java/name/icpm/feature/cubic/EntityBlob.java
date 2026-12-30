package name.icpm.feature.cubic;

import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/**
 * R196 {@code EntityBlob}（{@code EntityBlob.java:1-49}）：深红团块。
 *
 * <p>攻击倍率 3、胃蛋白酶通道。R196 里它是唯一一个「命中且掉血就给缓慢 V 50 tick」的胶质体
 * （见 {@link EntityGelatinousCube} 的 {@code attackEntityAsMob} 分支）。</p>
 */
public final class EntityBlob extends EntityGelatinousCube {

    public EntityBlob(World world) {
        super(world);
    }

    @Override
    public EntityCubic createInstance() {
        return new EntityBlob(this.world);
    }

    @Override
    public EnumParticleTypes getSquishParticle() {
        return EnumParticleTypes.SLIME;
    }

    @Override
    public ICPMDissolve.Type getDissolveType() {
        return ICPMDissolve.Type.PEPSIN;
    }

    @Override
    public int getAttackStrengthMultiplierForType() {
        return 3;
    }
}
