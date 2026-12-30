package name.icpm.feature.cubic;

import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/**
 * R196 {@code EntityJelly}（{@code EntityJelly.java:1-49}）：赭色果冻。
 *
 * <p>攻击倍率 2、走胃蛋白酶通道；光照门槛走怪物标准（{@code EntityMob.isValidLightLevel}）。</p>
 *
 * <p>R196 的 {@code getDropItemSubtype() == 1} 指向 MITE 自建的「果冻」物品，
 * 本工程尚未移植该物品，故当前不掉落（记录口径）。</p>
 */
public final class EntityJelly extends EntityGelatinousCube {

    public EntityJelly(World world) {
        super(world);
    }

    @Override
    public EntityCubic createInstance() {
        return new EntityJelly(this.world);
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
        return 2;
    }
}
