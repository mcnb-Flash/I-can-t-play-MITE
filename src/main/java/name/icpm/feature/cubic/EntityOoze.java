package name.icpm.feature.cubic;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.world.World;

/**
 * R196 {@code EntityOoze}（{@code EntityOoze.java:1-89}）：灰色软泥，会贴墙爬。
 *
 * <p>两个特征与其它胶质体不同：
 * <ul>
 *   <li>尺寸上限 2（R196 {@code setSize(int)} 里 {@code size < 2 ? size : 2}）；</li>
 *   <li>撞墙时把自己标记成「在爬」，{@code isOnLadder} 返回该标记，于是能在竖直面上升。</li>
 * </ul>
 *
 * <p>R196 的 {@code onUpdate_()} 里服务端每 tick 用 {@code isCollidedHorizontally} 刷新标记；
 * 1.12.2 走 {@link #onLivingUpdate()}。</p>
 */
public class EntityOoze extends EntityGelatinousCube {

    private static final DataParameter<Byte> IS_CLIMBING =
            EntityDataManager.createKey(EntityOoze.class, DataSerializers.BYTE);

    public EntityOoze(World world) {
        super(world);
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(IS_CLIMBING, (byte) 0);
    }

    public void setClimbing(boolean climbing) {
        this.dataManager.set(IS_CLIMBING, (byte) (climbing ? -1 : 0));
    }

    @Override
    public EntityCubic createInstance() {
        return new EntityOoze(this.world);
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
        return 3;
    }

    /** R196 {@code setSize(int)}：软泥最大只有 2 档。 */
    @Override
    protected void setSize(int size) {
        super.setSize(size < 2 ? size : 2);
    }

    @Override
    public boolean isOnLadder() {
        return this.dataManager.get(IS_CLIMBING) != 0;
    }

    @Override
    public void onLivingUpdate() {
        if (!this.world.isRemote) {
            this.setClimbing(this.collidedHorizontally);
        }
        super.onLivingUpdate();
    }

    /** R196 {@code isImmuneTo}：只有岩浆 / 魔法 / 雪球能伤到它。 */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        boolean vulnerable = source == DamageSource.LAVA
                || source.isMagicDamage()
                || (source.getTrueSource() instanceof net.minecraft.entity.projectile.EntitySnowball);
        if (!vulnerable) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
    }
}
