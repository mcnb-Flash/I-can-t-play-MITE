package name.icpm.feature.mob.creeper;

import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.EntityAIBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * R196 {@code EntityAICreeperSwell}（{@code EntityAICreeperSwell.java:1-80}）的 1.12.2 移植。
 *
 * <p>R196 改过原版这个 AI：起爆距离随血量、寻路状态变化，且按「膝盖 / 眼睛」两点做视线判定；
 * 地狱爬行者另有 16→36 与触发距离 ×2 的特化（{@code :40}、{@code :68}）。
 * 1.12.2 原版写死 9.0 / 49.0，无法表达这些，故整体替换该 AI（不是只改地狱爬行者）。</p>
 *
 * <p>逐句对照 {@code shouldExecute :26-44} / {@code startExecuting :47-51} /
 * {@code resetTask :53-56} / {@code updateTask :58-79}。</p>
 *
 * <p><b>平台取舍</b>：R196 的 {@code recently_took_damage_from_conspicuous_cactus}
 * （被仙人掌扎到会立刻起爆）依赖 MITE 的仙人掌伤害标记，1.12.2 无对应字段，
 * 该分支按平台缺表达手段记录；{@code canEntityBeSeenFrom(..., max_distance)} 的
 * 距离上限本端由外层 {@code distanceSq <= distance_limit_sq} 保证。</p>
 */
public class ICPMAICreeperSwell extends EntityAIBase {

    private final EntityCreeper swellingCreeper;
    private EntityLivingBase creeperAttackTarget;

    public ICPMAICreeperSwell(EntityCreeper creeper) {
        this.swellingCreeper = creeper;
        this.setMutexBits(1);   // R196 构造 :17
    }

    /** R196 {@code :26-44}（仙人掌分支按平台取舍省略）。 */
    @Override
    public boolean shouldExecute() {
        EntityLivingBase target = this.swellingCreeper.getAttackTarget();
        if (target == null) {
            return false;
        }
        float healthFraction = getHealthFraction();
        float triggerDistanceSq = this.swellingCreeper.getNavigator().noPath()
                ? 16.0F : (healthFraction < 1.0F ? 9.0F : 4.5F);
        if (this.swellingCreeper instanceof EntityInfernalCreeper) {
            triggerDistanceSq *= 2.0F;
        }
        return this.swellingCreeper.getDistanceSq(target) < (double) triggerDistanceSq;
    }

    /** R196 {@code :47-51}。 */
    @Override
    public void startExecuting() {
        this.swellingCreeper.getNavigator().clearPath();
        this.creeperAttackTarget = this.swellingCreeper.getAttackTarget();
    }

    /** R196 {@code :53-56}。 */
    @Override
    public void resetTask() {
        this.creeperAttackTarget = null;
    }

    /** R196 {@code :58-79}。 */
    @Override
    public void updateTask() {
        if (this.creeperAttackTarget == null) {
            this.swellingCreeper.setCreeperState(-1);
            return;
        }
        float healthFractionForSwelling = MathHelper.clamp(getHealthFraction(), 0.4F, 1.0F);
        float distanceLimitSq = (this.swellingCreeper instanceof EntityInfernalCreeper ? 36.0F : 16.0F)
                / healthFractionForSwelling;
        World world = this.swellingCreeper.world;
        List<EntityPlayer> players = world.playerEntities;
        double kneeY = this.swellingCreeper.getEntityBoundingBox().minY
                + (double) (this.swellingCreeper.height / 4.0F);
        double eyeY = this.swellingCreeper.posY + (double) this.swellingCreeper.getEyeHeight();
        for (EntityPlayer player : players) {
            if (player.getHealth() <= 0.0F
                    || this.swellingCreeper.getDistanceSq(player) > (double) distanceLimitSq) {
                continue;
            }
            if (!canSeeFrom(kneeY, player) && !canSeeFrom(eyeY, player)) {
                continue;
            }
            this.swellingCreeper.setCreeperState(1);
            return;
        }
        this.swellingCreeper.setCreeperState(-1);
    }

    /** R196 {@code player.canEntityBeSeenFrom(x, y, z, max_distance)} 的 1.12.2 等价。 */
    private boolean canSeeFrom(double fromY, EntityPlayer player) {
        Vec3d from = new Vec3d(this.swellingCreeper.posX, fromY, this.swellingCreeper.posZ);
        Vec3d to = new Vec3d(player.posX, player.posY + (double) player.getEyeHeight(), player.posZ);
        RayTraceResult result = this.swellingCreeper.world.rayTraceBlocks(from, to, false, true, false);
        return result == null || result.typeOfHit == RayTraceResult.Type.MISS;
    }

    private float getHealthFraction() {
        float max = this.swellingCreeper.getMaxHealth();
        return max <= 0.0F ? 1.0F : this.swellingCreeper.getHealth() / max;
    }

    public Entity getCreeper() {
        return this.swellingCreeper;
    }
}
