package name.icpm.feature.throwable;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityThrowable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

/**
 * R196 {@code EntityThrowable} 构造器里 MITE 改写的部分（1.12.2 移植）。
 *
 * <p><b>判决源</b>：{@code EntityThrowable.java:48-85, 101-106}。
 * 与 1.12.2 原版构造器的差异：
 * <ul>
 *   <li>初始速度倍率 {@code func_70182_d()}：砖 / 胶质球 {@code 1.2f}，
 *       蛛丝 {@code 0.8f}，其余 {@code 1.5f}（1.12.2 原版构造器硬编码 1.5）；</li>
 *   <li>散射系数（wander）：发射者是玩家时按等级
 *       {@code level < 0 ? 5.0f + level * -0.5f : 0.5 + 4.5 / (0.8 + (level + 1) / 5)^2}，
 *       非玩家为 {@code 1.0f}（1.12.2 原版固定 1.0）；</li>
 *   <li>发射者悬浮在液体中（{@code isSuspendedInLiquid()}）时 wander ×2；</li>
 *   <li>位置基准：眼睛高度再减 0.1、水平按朝向后退 0.16；</li>
 *   <li>朝向/速度：{@code motionX/Y/Z} 取朝向单位向量 × 0.4，再交给
 *       {@code setThrowableHeading(..., func_70182_d(), wander)}（1.12.2 同构方法为
 *       {@code shoot(double,double,double,float,float)}，内部同样是
 *       normalize + gaussian(0.0075 × wander) + ×speed）。</li>
 * </ul>
 */
final class ICPMThrowableHelper {

    private ICPMThrowableHelper() {
    }

    /** R196 {@code EntityThrowable(World, EntityLivingBase)} 的位置 / 速度初始化段。 */
    static void throwFrom(EntityThrowable entity, EntityLivingBase thrower, float speed) {
        entity.setLocationAndAngles(thrower.posX,
                thrower.posY + (double) thrower.getEyeHeight(), thrower.posZ,
                thrower.rotationYaw, thrower.rotationPitch);
        entity.posX -= (double) (MathHelper.cos(entity.rotationYaw / 180.0F * (float) Math.PI) * 0.16F);
        entity.posY -= 0.1D;
        entity.posZ -= (double) (MathHelper.sin(entity.rotationYaw / 180.0F * (float) Math.PI) * 0.16F);
        entity.setPosition(entity.posX, entity.posY, entity.posZ);

        float base = 0.4F;
        entity.motionX = -MathHelper.sin(entity.rotationYaw / 180.0F * (float) Math.PI)
                * MathHelper.cos(entity.rotationPitch / 180.0F * (float) Math.PI) * base;
        entity.motionZ = MathHelper.cos(entity.rotationYaw / 180.0F * (float) Math.PI)
                * MathHelper.cos(entity.rotationPitch / 180.0F * (float) Math.PI) * base;
        entity.motionY = -MathHelper.sin((entity.rotationPitch + 0.0F) / 180.0F * (float) Math.PI) * base;

        float wander = wanderFor(thrower);
        if (isSuspendedInLiquid(thrower)) {
            wander *= 2.0F;
        }
        entity.shoot(entity.motionX, entity.motionY, entity.motionZ, speed, wander);
    }

    /** R196 {@code EntityThrowable.java:64-68} 的玩家等级散射公式。 */
    static float wanderFor(EntityLivingBase thrower) {
        if (thrower instanceof EntityPlayer) {
            int level = ((EntityPlayer) thrower).experienceLevel;
            if (level < 0) {
                return 5.0F + (float) level * -0.5F;
            }
            return (float) (0.5D + 4.5D / Math.pow(0.8D + (double) (level + 1) / 5.0D, 2.0D));
        }
        return 1.0F;
    }

    /**
     * R196 {@code Entity.isSuspendedInLiquid()}：不在骑乘 / 不在地面、处于水或岩浆中，
     * 且脚下 0.2 格内没有可站立方块。1.12.2 用首个碰撞箱下方方块近似
     * {@code getBlockRestingOn(0.2f)}。
     */
    static boolean isSuspendedInLiquid(EntityLivingBase entity) {
        if (entity.getRidingEntity() != null || entity.onGround) {
            return false;
        }
        if (!entity.isInWater() && !entity.isInLava()) {
            return false;
        }
        BlockPos below = new BlockPos(entity.posX, entity.getEntityBoundingBox().minY - 0.2D, entity.posZ);
        return !entity.world.getBlockState(below).getMaterial().isSolid();
    }
}
