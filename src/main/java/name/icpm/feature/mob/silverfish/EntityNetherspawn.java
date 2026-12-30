package name.icpm.feature.mob.silverfish;

import net.minecraft.block.material.Material;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntitySnowball;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

/**
 * R196 {@code EntityNetherspawn}（下界蠹虫，{@code EntityNetherspawn.java:1-78}）的 1.12.2 移植。
 *
 * <p>逐条对照：</p>
 * <ul>
 *   <li>{@code :16-19} 构造避水（R196 {@code setAvoidsWater(true)} → 本端 {@code setCanSwim(false)}）；</li>
 *   <li>{@code :21-37} 客户端每 tick 大烟粒子；湿身时额外蒸汽。服务端湿身时每 2~8 tick
 *       播放 fizz，且按「在水里必中 / 不在水里 1/4」造成 1 点水伤；</li>
 *   <li>{@code :39-42} 不怕火；</li>
 *   <li>{@code :44-47} 碎片粒子（平台无对应物品，见取舍）；</li>
 *   <li>{@code :49-56} 爆炸不破坏 netherrack / 下界石英矿 / 金矿；</li>
 *   <li>{@code :58-61} 雪球可伤；</li>
 *   <li>{@code :63-76} 致死且非湿身、非岩浆、非雪球、非水伤 → 碎片特效 + 1.0 带火爆炸 + setDead。</li>
 * </ul>
 *
 * <p><b>平台取舍</b>：</p>
 * <ul>
 *   <li>R196 {@code shouldExplodeBlock} 是 {@code Explosion} 的回调，1.12.2 无对应钩子；
 *       「不炸下界岩/石英矿/金矿」本端按平台缺表达手段记录。</li>
 *   <li>{@code EntityDamageResult.entityWasDestroyed()} 本端以 {@code getHealth() <= 0} 判定；
 *       {@code EnumEntityFX.frags} 专用碎片粒子无对应物品，不生成（不编造替代品）。</li>
 *   <li>R196 {@code spawnSteamParticles} 本端以 {@code CLOUD} 粒子近似。</li>
 *   <li>{@code Explosion.java:114}：本类与地狱爬行者的爆炸带火，已在
 *       {@code ICPMCreeperHooks.onCreateExplosion} 里按 {@code causesFire=true} 接线；
 *       但 {@code attackEntityFrom} 里的自爆走 {@code World.newExplosion(..., true, true)} 直接表达。</li>
 * </ul>
 */
public class EntityNetherspawn extends EntitySilverfish {

    private int ticksUntilNextFizzSound;

    public EntityNetherspawn(World world) {
        super(world);
        if (this.getNavigator() instanceof net.minecraft.pathfinding.PathNavigateGround) {
            ((net.minecraft.pathfinding.PathNavigateGround) this.getNavigator()).setCanSwim(false);
        }
    }

    /** R196 {@code onLivingUpdate :21-37}。 */
    @Override
    public void onLivingUpdate() {
        if (this.world.isRemote) {
            if (this.isWet()) {
                int count = this.isInWater() ? 10 : 1;
                for (int i = 0; i < count; ++i) {
                    this.world.spawnParticle(EnumParticleTypes.CLOUD,
                            this.posX + (this.rand.nextDouble() - 0.5D) * this.width,
                            this.posY + this.rand.nextDouble() * this.height,
                            this.posZ + (this.rand.nextDouble() - 0.5D) * this.width,
                            0.0D, 0.05D, 0.0D);
                }
            }
            this.world.spawnParticle(EnumParticleTypes.SMOKE_LARGE,
                    this.posX + (this.rand.nextDouble() - 0.5D) * this.width,
                    this.posY + this.rand.nextDouble() * this.height,
                    this.posZ + (this.rand.nextDouble() - 0.5D) * this.width,
                    0.0D, 0.0D, 0.0D);
        } else if (this.isWet() && --this.ticksUntilNextFizzSound <= 0) {
            this.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.7F,
                    1.6F + (this.rand.nextFloat() - this.rand.nextFloat()) * 0.4F);
            this.ticksUntilNextFizzSound = this.rand.nextInt(7) + 2;
            if (this.rand.nextInt(this.isInWater() ? 1 : 4) == 0) {
                this.attackEntityFrom(DamageSource.DROWN, 1.0F);
            }
        }
        super.onLivingUpdate();
    }

    /** R196 {@code isHarmedByFire()} = false。 */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source != null && source.isFireDamage()) {
            return false;
        }
        boolean result = super.attackEntityFrom(source, amount);
        // R196 :63-76（entityWasDestroyed 且非湿身/非岩浆/非雪球/非水伤）
        if (result && this.getHealth() <= 0.0F && !this.isWet()
                && !this.isInsideOfMaterial(Material.LAVA)
                && !(source != null && source.getImmediateSource() instanceof EntitySnowball)
                && source != DamageSource.DROWN) {
            this.world.newExplosion(this, this.posX, this.posY + (double) (this.height / 4.0F),
                    this.posZ, 1.0F, true, true);
            this.setDead();
        }
        return result;
    }

    /** R196 变体经验 10（{@code EntitySilverfish.java:44-47}）。 */
    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return 10;
    }

    @Override
    protected ResourceLocation getLootTable() {
        return null;
    }

    /** 供 {@code ICPMCreeperHooks} 判带火爆炸用。 */
    public boolean isNetherspawn() {
        return true;
    }
}
