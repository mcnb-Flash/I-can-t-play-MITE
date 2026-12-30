package name.icpm.feature.cubic;

import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/**
 * R196 {@code EntityPudding}（{@code EntityPudding.java:1-59}）：黑布丁。
 *
 * <p>攻击倍率 4、走酸液通道（{@code DamageSource.acid}）。
 * 免疫判定在 R196 是 {@code isImmuneTo}：只受「火 / 岩浆 / 魔法 / 雪球」伤害。
 * 1.12.2 没有统一的 {@code isImmuneTo} 入口，这里改在 {@code attackEntityFrom} 里表达。</p>
 */
public class EntityPudding extends EntityGelatinousCube {

    public EntityPudding(World world) {
        super(world);
    }

    @Override
    public EntityCubic createInstance() {
        return new EntityPudding(this.world);
    }

    @Override
    public EnumParticleTypes getSquishParticle() {
        return EnumParticleTypes.SLIME;
    }

    @Override
    public ICPMDissolve.Type getDissolveType() {
        return ICPMDissolve.Type.ACID;
    }

    @Override
    public int getAttackStrengthMultiplierForType() {
        return 4;
    }

    @Override
    public boolean attackEntityFrom(net.minecraft.util.DamageSource source, float amount) {
        boolean immune = !source.isFireDamage()
                && source != net.minecraft.util.DamageSource.LAVA
                && !source.isMagicDamage()
                && !source.isProjectile();
        if (immune) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }
}
