package name.icpm.feature.cubic;

import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/**
 * R196 {@code EntitySlime}（{@code EntitySlime.java:1-36}）：绿史莱姆。
 *
 * <p>R196 里它是 {@code EntityGelatinousCube} 的最薄一层——只定粒子、消化介质和攻击倍率。
 * 1.12.2 已有原版 {@code EntitySlime}，本类是其 R196 行为的替代实现，
 * 由生成期替换接管（见 {@code ICPMMobSpawnSubstitution}）。</p>
 */
public final class EntityMiteSlime extends EntityGelatinousCube {

    public EntityMiteSlime(World world) {
        super(world);
    }

    @Override
    public EntityCubic createInstance() {
        return new EntityMiteSlime(this.world);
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
        return 1;
    }
}
