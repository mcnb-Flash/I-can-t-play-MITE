package name.icpm.entity.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/**
 * R196 其余独有 AI 的 1.21.11 忠实移植。
 *
 * <ul>
 *   <li>{@link AvoidPotentialPredatorsGoal} ← {@code EntityAIAvoidPotentialPredators.java}</li>
 *   <li>{@link RepairItemSeekGoal} ← {@code EntityAIMoveToRepairItem.java} + {@code EntityAIMoveToItem.java}</li>
 *   <li>{@link TargetIfHostileToPlayersGoal} ← {@code EntityAITargetIfHostileToPlayers.java}</li>
 *   <li>{@link WanderBackToSpawnGoal} ← {@code EntityAIWanderBackToSpawnPoint.java}</li>
 *   <li>{@link WitchRoamingGoal} ← {@code EntityAIWitchRoaming.java}</li>
 * </ul>
 */
public final class R196ExtraGoals {

    private R196ExtraGoals() {
    }

    /** 与主树 ICPMMoonPhase.java:100-101 同口径（1.21.11 Level 无 isDay()）。 */
    private static boolean isNight(Level level) {
        return level.getDayTime() % 24000L >= 13000L;
    }

    private static double distSq(double x, double y, double z, Entity e) {
        double dx = x - e.getX();
        double dy = y - e.getY();
        double dz = z - e.getZ();
        return dx * dx + dy * dy + dz * dz;
    }

    /** R196 {@code EntityAIAvoidPotentialPredators.java:10-96}。 */
    public static final class AvoidPotentialPredatorsGoal extends Goal {
        private static final int MAX_PATH = 32;

        private final Mob owner;
        private final float speed;
        private List<LivingEntity> predators = List.of();
        private double nearestPredatorDistSq = Double.MAX_VALUE;
        private Path path;

        public AvoidPotentialPredatorsGoal(Mob owner, float speed) {
            this.owner = owner;
            this.speed = speed;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        private double nearestDistSq(double x, double y, double z) {
            double best = Double.MAX_VALUE;
            for (LivingEntity p : predators) {
                double d = distSq(x, y, z, p);
                if (d < best) {
                    best = d;
                }
            }
            return best;
        }

        private boolean isPredatorAttacking() {
            for (LivingEntity p : predators) {
                if (p instanceof Mob m && m.getTarget() == owner) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canUse() {
            RandomSource rand = owner.getRandom();
            if (rand.nextInt(10) > 0) {
                return false;
            }
            AABB bb = new AABB(
                    owner.getX() - MAX_PATH, owner.getY() - 4.0, owner.getZ() - MAX_PATH,
                    owner.getX() + MAX_PATH, owner.getY() + 4.0, owner.getZ() + MAX_PATH);
            List<LivingEntity> found = new ArrayList<>(owner.level().getEntitiesOfClass(Monster.class, bb));
            // R196 :22-25 害羞马（isShy=成年 && 未驯服 && temper<=0）把玩家也视作捕食者；
            // 1.21.11 Horse 已移除 temper，按「成年未驯服」近似（平台口径）。
            if (owner instanceof Horse horse && !horse.isBaby() && !horse.isTamed()) {
                found.addAll(owner.level().getEntitiesOfClass(Player.class, bb));
            }
            predators = found;
            nearestPredatorDistSq = nearestDistSq(owner.getX(), owner.getY(), owner.getZ());
            // R196 :29：最近捕食者 < (32^2 / 4) = 256（16 格）
            return nearestPredatorDistSq < (double) (MAX_PATH * MAX_PATH / 4);
        }

        @Override
        public boolean canContinueToUse() {
            return path != null && !owner.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos self = owner.blockPosition();
            RandomSource rand = owner.getRandom();
            Level level = owner.level();
            double bestDist = nearestPredatorDistSq;
            Path chosen = null;
            // R196 :44-70：16 次随机采样，选离捕食者最远且可寻路的点
            for (int attempt = 0; attempt < 16; ++attempt) {
                int tx = self.getX() + rand.nextInt(MAX_PATH * 2 + 1) - MAX_PATH;
                int ty = self.getY() + rand.nextInt(7) - 3;
                int tz = self.getZ() + rand.nextInt(MAX_PATH * 2 + 1) - MAX_PATH;
                for (int i = 0; i < 8; ++i) {
                    BlockPos below = new BlockPos(tx, ty - 1, tz);
                    if (!level.getBlockState(below).isAir()) {
                        break;
                    }
                    --ty;
                }
                for (int i = 0; i < 8; ++i) {
                    BlockPos here = new BlockPos(tx, ty, tz);
                    if (level.getBlockState(here).isAir()) {
                        break;
                    }
                    ++ty;
                }
                if (nearestDistSq(tx, ty, tz) <= bestDist) {
                    continue;
                }
                Path candidate = owner.getNavigation().createPath(new BlockPos(tx, ty, tz), MAX_PATH);
                if (candidate == null || candidate.isDone()) {
                    continue;
                }
                BlockPos end = candidate.getNodePos(candidate.getNodeCount() - 1);
                double endDist = nearestDistSq(end.getX() + 0.5, end.getY(), end.getZ() + 0.5);
                if (endDist > bestDist) {
                    bestDist = endDist;
                    chosen = candidate;
                }
            }
            path = chosen;
            if (chosen != null) {
                owner.getNavigation().moveTo(chosen, speed * (isPredatorAttacking() ? 1.2f : 1.0f));
            }
        }

        @Override
        public void stop() {
            path = null;
            predators = List.of();
        }
    }

    /** R196 {@code EntityAIMoveToRepairItem.java:8-35} + {@code EntityAIMoveToItem.java:7-54}。 */
    public static final class RepairItemSeekGoal extends Goal {
        private static final int MAX_PATH = 16;

        private final Mob owner;
        private final float speed;
        private ItemEntity selected;

        public RepairItemSeekGoal(Mob owner, float speed) {
            this.owner = owner;
            this.speed = speed;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        /** R196 EntitySnowman.isRepairItem：雪球；可覆盖其子类erial。 */
        protected boolean isRepairItem(net.minecraft.world.item.ItemStack stack) {
            return stack.is(Items.SNOWBALL);
        }

        private ItemEntity findNearest() {
            AABB bb = owner.getBoundingBox().inflate(MAX_PATH, MAX_PATH / 4.0, MAX_PATH);
            ItemEntity best = null;
            double bestDist = Double.MAX_VALUE;
            for (ItemEntity e : owner.level().getEntitiesOfClass(ItemEntity.class, bb)) {
                if (e.isRemoved() || !isRepairItem(e.getItem())) {
                    continue;
                }
                double d = owner.distanceToSqr(e);
                if (d < bestDist) {
                    bestDist = d;
                    best = e;
                }
            }
            return best;
        }

        @Override
        public boolean canUse() {
            if (owner.getHealth() >= owner.getMaxHealth()) {
                return false;
            }
            if (owner.getRandom().nextInt(40) > 0) {
                return false;
            }
            selected = findNearest();
            return selected != null;
        }

        @Override
        public boolean canContinueToUse() {
            return selected != null && !selected.isRemoved()
                    && owner.getHealth() < owner.getMaxHealth();
        }

        @Override
        public void start() {
            if (selected != null) {
                owner.getNavigation().moveTo(selected, speed);
            }
        }

        @Override
        public void tick() {
            if (selected == null || selected.isRemoved()) {
                return;
            }
            if (owner.distanceToSqr(selected) <= 2.25) {
                owner.heal(1.0f);
                selected.getItem().shrink(1);
                if (selected.getItem().isEmpty()) {
                    selected.discard();
                }
                selected = null;
            }
        }

        @Override
        public void stop() {
            selected = null;
            owner.getNavigation().stop();
        }
    }

    /** R196 {@code EntityAITargetIfHostileToPlayers.java:7-20}。 */
    public static final class TargetIfHostileToPlayersGoal extends Goal {
        private final Mob owner;
        private final BooleanSupplier hostileCondition;
        private final double range;

        public TargetIfHostileToPlayersGoal(Mob owner, BooleanSupplier hostileCondition, double range) {
            this.owner = owner;
            this.hostileCondition = hostileCondition;
            this.range = range;
            this.setFlags(EnumSet.of(Goal.Flag.TARGET));
        }

        @Override
        public boolean canUse() {
            if (!hostileCondition.getAsBoolean()) {
                return false;
            }
            AABB bb = owner.getBoundingBox().inflate(range, 8.0, range);
            for (Player p : owner.level().getEntitiesOfClass(Player.class, bb)) {
                if (!p.isSpectator() && p.isAlive()) {
                    owner.setTarget(p);
                    return true;
                }
            }
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            LivingEntity target = owner.getTarget();
            return hostileCondition.getAsBoolean() && target != null && target.isAlive();
        }
    }

    /** R196 {@code EntityAIWanderBackToSpawnPoint.java:7-24}。 */
    public static final class WanderBackToSpawnGoal extends Goal {
        private final Mob owner;
        private final float speed;
        private final Supplier<BlockPos> spawnSupplier;

        public WanderBackToSpawnGoal(Mob owner, float speed, Supplier<BlockPos> spawnSupplier) {
            this.owner = owner;
            this.speed = speed;
            this.spawnSupplier = spawnSupplier;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            BlockPos spawn = spawnSupplier.get();
            return spawn != null
                    && owner.getRandom().nextInt(40) <= 0
                    && owner.blockPosition().distSqr(spawn) >= 64.0;
        }

        @Override
        public boolean canContinueToUse() {
            BlockPos spawn = spawnSupplier.get();
            return spawn != null && owner.blockPosition().distSqr(spawn) >= 64.0
                    && !owner.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos spawn = spawnSupplier.get();
            if (spawn != null) {
                Path path = owner.getNavigation().createPath(spawn, 16);
                if (path != null) {
                    owner.getNavigation().moveTo(path, speed);
                }
            }
        }

        @Override
        public void stop() {
            owner.getNavigation().stop();
        }
    }

    /** R196 {@code EntityAIWitchRoaming.java:7-32}。 */
    public static final class WitchRoamingGoal extends Goal {
        private final Mob owner;
        private final Supplier<BlockPos> spawnSupplier;

        public WitchRoamingGoal(Mob owner, Supplier<BlockPos> spawnSupplier) {
            this.owner = owner;
            this.spawnSupplier = spawnSupplier;
            this.setFlags(EnumSet.of(Goal.Flag.MOVE));
        }

        private boolean isPlayerNearSpawn(BlockPos spawn, double radius) {
            if (spawn == null) {
                return false;
            }
            AABB bb = new AABB(
                    spawn.getX() + 0.5 - radius, spawn.getY() + 0.5 - radius, spawn.getZ() + 0.5 - radius,
                    spawn.getX() + 0.5 + radius, spawn.getY() + 0.5 + radius, spawn.getZ() + 0.5 + radius);
            return !owner.level().getEntitiesOfClass(Player.class, bb).isEmpty();
        }

        @Override
        public boolean canUse() {
            BlockPos spawn = spawnSupplier.get();
            return spawn != null
                    && isNight(owner.level())
                    && !isPlayerNearSpawn(spawn, 16.0)
                    && owner.getRandom().nextInt(100) <= 0;
        }

        @Override
        public boolean canContinueToUse() {
            BlockPos spawn = spawnSupplier.get();
            return spawn != null
                    && isNight(owner.level())
                    && owner.blockPosition().distSqr(spawn) <= 4096.0
                    && !isPlayerNearSpawn(spawn, 16.0)
                    && owner.getRandom().nextInt(4000) != 0
                    && !owner.getNavigation().isDone();
        }

        @Override
        public void start() {
            BlockPos spawn = spawnSupplier.get();
            if (spawn == null) {
                return;
            }
            RandomSource rand = owner.getRandom();
            // R196 :24：findPathAwayFromXYZ(spawn, 16, 48, true)
            for (int attempt = 0; attempt < 16; ++attempt) {
                int dx = rand.nextInt(97) - 48;
                int dz = rand.nextInt(97) - 48;
                BlockPos candidate = new BlockPos(spawn.getX() + dx, spawn.getY(), spawn.getZ() + dz);
                double dSq = candidate.distSqr(spawn);
                if (dSq < 16.0 * 16.0 || dSq > 48.0 * 48.0) {
                    continue;
                }
                Path path = owner.getNavigation().createPath(candidate, 16);
                if (path != null && !path.isDone()) {
                    owner.getNavigation().moveTo(path, 1.0);
                    return;
                }
            }
        }

        @Override
        public void stop() {
            owner.getNavigation().stop();
        }
    }
}
