package name.icpm.feature.livestock.ai;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntitySilverfish;
import net.minecraft.entity.monster.EntitySlime;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMWorldScan;

/**
 * R196 {@code EntityAIAvoidPotentialPredators}：附近有捕食者就躲。
 *
 * <p>判决源 {@code EntityAIAvoidPotentialPredators.java:19-112}、{@code World.java:3779-3787
 * getPredatorsWithinAABBForEntity}。
 *
 * <p>"捕食者"在 R196 里是虚方法 {@code EntityLivingBase.preysUpon(Entity)} 的返回值。
 * 对家畜返回 true 的有：狼（未驯服、非幼年）、僵尸、食尸鬼、蠹虫、蝙蝠类、史莱姆类，
 * 以及"只吃鸡"的蜘蛛。1.12.2 侧按这些逐个对上（见 {@link #isPredatorOf}）。
 *
 * <p>躲法：撒 16 个点，挑"离最近的捕食者最远"的那个；捕食者正锁定自己时跑快 20%。
 */
public class ICPMAIAvoidPotentialPredators extends ICPMAIMovementTask {

    private static final int MAX_PATH_LENGTH = 32;

    private final EntityAnimal livestock;
    private double distanceSqToNearestPredator;
    private List<EntityLiving> predators = new ArrayList<EntityLiving>();

    public ICPMAIAvoidPotentialPredators(EntityAnimal owner, float movementSpeed, boolean swimIfNecessary) {
        super(owner, movementSpeed, swimIfNecessary);
        this.livestock = owner;
    }

    @Override
    public boolean shouldExecute() {
        // 只有 1/10 的几率才认真扫一遍，避免每 tick 全量搜索周围 64×8×64
        if (owner.getRNG().nextInt(10) > 0) {
            return false;
        }
        AxisAlignedBB box = new AxisAlignedBB(
                livestock.posX - (double) MAX_PATH_LENGTH, livestock.posY - 4.0D, livestock.posZ - (double) MAX_PATH_LENGTH,
                livestock.posX + (double) MAX_PATH_LENGTH, livestock.posY + 4.0D, livestock.posZ + (double) MAX_PATH_LENGTH);
        predators = collectPredators(box);
        distanceSqToNearestPredator = distanceSqToNearestPredator(
                MathHelper.floor(livestock.posX), MathHelper.floor(livestock.posY),
                MathHelper.floor(livestock.posZ));
        // 四分之一射程（16 格）内才算威胁
        return distanceSqToNearestPredator < (double) (MAX_PATH_LENGTH * MAX_PATH_LENGTH / 4);
    }

    private List<EntityLiving> collectPredators(AxisAlignedBB box) {
        List<EntityLiving> found = new ArrayList<EntityLiving>();
        for (Entity entity : livestock.world.getEntitiesInAABBexcluding(livestock, box, null)) {
            if (entity instanceof EntityLiving && isPredatorOf((EntityLiving) entity, livestock)) {
                found.add((EntityLiving) entity);
            }
        }
        return found;
    }

    /**
     * R196 {@code preysUpon} 在家畜这一侧的全部实现。
     *
     * <p>原版僵尸在 1.12.2 并不猎食动物，但 MITE 的会，所以这里显式打开。
     * 蜘蛛只吃鸡（{@code EntityArachnid:185-187}），这点必须保留，否则牧场的羊群会被蜘蛛追着跑。
     */
    private static boolean isPredatorOf(EntityLiving predator, EntityAnimal prey) {
        if (predator instanceof EntityWolf) {
            EntityWolf wolf = (EntityWolf) predator;
            return !wolf.isTamed() && !wolf.isChild();
        }
        if (predator instanceof EntityZombie || predator instanceof EntitySilverfish || predator instanceof EntitySlime) {
            return true;
        }
        if (predator instanceof EntitySpider) {
            return prey instanceof EntityChicken;
        }
        if (predator instanceof name.icpm.feature.mob.undead.EntityGhoul) {
            return true;
        }
        return false;
    }

    private double distanceSqToNearestPredator(int x, int y, int z) {
        double nearest = Double.MAX_VALUE;
        for (EntityLiving predator : predators) {
            double distanceSq = ICPMWorldScan.distanceSq(
                    (double) x - predator.posX, (double) y - predator.posY, (double) z - predator.posZ);
            if (distanceSq < nearest) {
                nearest = distanceSq;
            }
        }
        return nearest;
    }

    @Override
    protected Path getMovementPath() {
        int preyX = MathHelper.floor(livestock.posX);
        int preyY = MathHelper.floor(livestock.posY);
        int preyZ = MathHelper.floor(livestock.posZ);
        double longestDistanceSq = distanceSqToNearestPredator;
        Path selected = null;
        int domainSize = MAX_PATH_LENGTH * 2 + 1;

        for (int attempt = 0; attempt < 16; attempt++) {
            int dx = nextInt(domainSize) - MAX_PATH_LENGTH;
            int dy = nextSevenMinusThree();
            int dz = nextInt(domainSize) - MAX_PATH_LENGTH;
            int trialX = preyX + dx;
            int trialY = preyY + dy;
            int trialZ = preyZ + dz;

            for (int i = 0; i < 8 && ICPMWorldScan.isAirOrPassable(world, trialX, trialY - 1, trialZ, false); i++) {
                trialY--;
            }
            for (int i = 0; i < 8 && !ICPMWorldScan.isAirOrPassable(world, trialX, trialY, trialZ, false); i++) {
                trialY++;
            }
            double distanceSq = distanceSqToNearestPredator(trialX, trialY, trialZ);
            if (!(distanceSq > longestDistanceSq)) {
                continue;
            }
            Path path = owner.getNavigator().getPathToXYZ((double) trialX, (double) trialY, (double) trialZ);
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            distanceSq = distanceSqToNearestPredator(end.x, end.y, end.z);
            if (!(distanceSq > longestDistanceSq)) {
                continue;
            }
            longestDistanceSq = distanceSq;
            selected = path;
        }
        return selected;
    }

    private boolean isPredatorAttacking() {
        for (EntityLivingBase predator : predators) {
            if (predator instanceof EntityLiving && ((EntityLiving) predator).getAttackTarget() == owner) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected float getMovementSpeed() {
        return super.getMovementSpeed() * (isPredatorAttacking() ? 1.2F : 1.0F);
    }

    @Override
    public void resetTask() {
        super.resetTask();
        predators = new ArrayList<EntityLiving>();
    }
}
