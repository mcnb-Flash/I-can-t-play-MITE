package name.icpm.feature.watcher;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFence;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.entity.ai.EntityAIBase;

import name.icpm.feature.moon.ICPMMoonPhase;

/**
 * R196 {@code EntityAIWatchAnimal.java:19-199} 的 1.12.2 逐条移植。
 *
 * <p>职责：当目标就在墙/栅栏/土块另一侧时，沿视线找到挡路的方块并驱动
 * {@link ICPMAnimalWatcher} 逐格挖穿，而不是盲目绕路。mutexBits=3 与 R196 一致。</p>
 *
 * <p><b>平台口径（非跳过）</b>：R196 的 {@code getBlockCollisionForPhysicalReach} 与
 * {@code checkForLineOfPhysicalReach} 使用 1.6.4 的自定义 Raycast 系统；
 * 1.12.2 以 {@code World.rayTraceBlocks} 求首个命中方块，视线可达用
 * {@code EntityLivingBase.canEntityBeSeen} 判定。</p>
 */
public class ICPMAIWatchAnimal extends EntityAIBase {

    private final EntityMob digger;
    /** R196 {@code EntityAIWatchAnimal.java:22} 恒 false。 */
    private static final boolean PLAYER_ATTACKS_ALWAYS_RESET_DIGGING = false;

    public ICPMAIWatchAnimal(EntityMob attacker) {
        this.digger = attacker;
        this.setMutexBits(3);
    }

    private boolean canSeeTarget(boolean ignoreLeaves) {
        EntityLivingBase target = this.digger.getAttackTarget();
        return target != null && this.digger.canEntityBeSeen(target);
    }

    private boolean isFrenzied() {
        return ICPMMoonPhase.isBloodMoon(this.digger.world);
    }

    private boolean isHoldingAnEffectiveTool(IBlockState state) {
        ItemStack held = this.digger.getHeldItemMainhand();
        return !held.isEmpty() && held.getItem() instanceof ItemTool
                && held.getItem().getDestroySpeed(held, state) > 0.0F;
    }

    private boolean isTargettingAPlayer() {
        return this.digger.getAttackTarget() instanceof EntityPlayer;
    }

    private boolean isRestrictedBlock(Block block) {
        return block instanceof BlockFence;
    }

    private RayTraceResult getIntersectingBlock(Vec3d origin, Vec3d target) {
        return this.digger.world.rayTraceBlocks(origin, target, false, true, false);
    }

    private boolean canHitTargetByPathing() {
        EntityLivingBase target = this.digger.getAttackTarget();
        if (target == null) {
            return false;
        }
        Path path = this.digger.getNavigator().getPathToEntityLiving(target);
        if (path == null || path.isFinished()) {
            return false;
        }
        net.minecraft.pathfinding.PathPoint end = path.getFinalPathPoint();
        Vec3d from = new Vec3d(end.x + 0.5D, end.y, end.z + 0.5D);
        return this.getIntersectingBlock(from,
                ICPMAnimalWatcher.getTargetEntityCenterPosForBlockDestroying(target)) == null;
    }

    private boolean couldGetCloserByPathing() {
        EntityLivingBase target = this.digger.getAttackTarget();
        if (target == null) {
            return false;
        }
        double distance = this.digger.getDistance(target.posX, target.posY, target.posZ);
        Path path = this.digger.getNavigator().getPathToEntityLiving(target);
        if (path == null || path.isFinished()) {
            return false;
        }
        net.minecraft.pathfinding.PathPoint end = path.getFinalPathPoint();
        double x = end.x + 0.5D;
        double y = end.y;
        double z = end.z + 0.5D;
        double dx = x - target.posX;
        double dy = y - target.posY;
        double dz = z - target.posZ;
        return Math.sqrt(dx * dx + dy * dy + dz * dz) < distance - 2.0D;
    }

    @Override
    public boolean shouldExecute() {
        if (ICPMAnimalWatcher.isHoldingItemThatPreventsDigging(this.digger)) {
            return false;
        }
        if (!ICPMAnimalWatcher.isDiggingEnabled(this.digger) && !this.canSeeTarget(false)) {
            return false;
        }
        EntityLivingBase target = this.digger.getAttackTarget();
        if (target == null) {
            return false;
        }
        BlockPos selfPos = this.digger.getPosition();
        BlockPos targetPos = target.getPosition();
        if (selfPos.equals(targetPos)) {
            return false;
        }
        if (ICPMAnimalWatcher.isDestroyingBlock(this.digger)) {
            BlockPos digging = ICPMAnimalWatcher.getDestroyBlockPos(this.digger);
            if (ICPMAnimalWatcher.canDestroyBlock(this.digger, digging, true)) {
                return true;
            }
        } else if (this.digger.getRNG().nextInt(20) != 0) {
            return false;
        }
        World world = this.digger.world;
        float distance = this.digger.getDistance(target);
        if (distance > 16.0F) {
            return false;
        }
        int footY = (int) Math.floor(this.digger.posY + 0.001D);
        if (distance * distance > 2.0F) {
            int x = targetPos.getX();
            int z = targetPos.getZ();
            int y = (int) Math.floor(target.posY + 0.001D);
            while (--y >= footY) {
                if (ICPMAnimalWatcher.setBlockToDig(this.digger, new BlockPos(x, y, z), true)) {
                    return true;
                }
            }
        }
        if (distance > 8.0F) {
            return false;
        }
        boolean canAttackerSeeTarget = isAirOrPassable(world, new BlockPos(
                this.digger.posX, (int) Math.floor(this.digger.posY + this.digger.getEyeHeight() + 1.0D),
                this.digger.posZ)) && this.digger.canEntityBeSeen(target);
        float maxDistance = canAttackerSeeTarget ? 8.0F : (this.isFrenzied() ? 6.0F : 4.0F);
        if (distance > maxDistance) {
            return false;
        }
        this.digger.getNavigator().getPathToEntityLiving(target);
        if (!this.digger.getNavigator().noPath()) {
            return false;
        }
        if (this.digger.getDistanceSq(target) <= 2.0D && this.digger.canEntityBeSeen(target)) {
            return false;
        }
        Vec3d targetCenter = ICPMAnimalWatcher.getTargetEntityCenterPosForBlockDestroying(target);
        Vec3d eye = ICPMAnimalWatcher.getEyePosForBlockDestroying(this.digger);
        Vec3d leg = ICPMAnimalWatcher.getAttackerLegPosForBlockDestroying(this.digger);

        if (isAirOrPassable(world, new BlockPos(targetPos.getX(),
                (int) Math.floor(target.posY + target.height) + 1, targetPos.getZ()))) {
            RayTraceResult rc = this.getIntersectingBlock(eye, targetCenter.add(0.0D, 1.0D, 0.0D));
            if (rc != null && rc.typeOfHit == RayTraceResult.Type.BLOCK
                    && this.tryDigAlongRay(rc, footY)) {
                return true;
            }
        }
        RayTraceResult rc = this.getIntersectingBlock(eye, targetCenter);
        if (rc != null && rc.typeOfHit == RayTraceResult.Type.BLOCK
                && this.tryDigAlongRay(rc, footY)) {
            return true;
        }
        rc = this.getIntersectingBlock(leg, targetCenter);
        if (rc == null || rc.typeOfHit != RayTraceResult.Type.BLOCK) {
            return false;
        }
        IBlockState state = world.getBlockState(rc.getBlockPos());
        if (this.isRestrictedBlock(state.getBlock())
                && !this.isHoldingAnEffectiveTool(state)
                && !this.isTargettingAPlayer()) {
            return false;
        }
        BlockPos hitPos = rc.getBlockPos();
        if (!isAirOrPassable(world, hitPos.up()) && !ICPMAnimalWatcher.blockWillFall(world, hitPos.up())) {
            return false;
        }
        return ICPMAnimalWatcher.setBlockToDig(this.digger, hitPos, false);
    }

    /** R196 {@code :98-127}：命中块若非栅栏（或持有效工具/目标是玩家），从命中格向下逐格尝试挖。 */
    private boolean tryDigAlongRay(RayTraceResult rc, int footY) {
        BlockPos pos = rc.getBlockPos();
        IBlockState state = this.digger.world.getBlockState(pos);
        if (this.isRestrictedBlock(state.getBlock())
                && !this.isHoldingAnEffectiveTool(state)
                && !this.isTargettingAPlayer()) {
            return false;
        }
        int y = pos.getY() + 1;
        while (y >= footY) {
            if (ICPMAnimalWatcher.setBlockToDig(this.digger, new BlockPos(pos.getX(), y, pos.getZ()), true)) {
                return true;
            }
            y--;
        }
        return false;
    }

    private static boolean isAirOrPassable(World world, BlockPos pos) {
        return ICPMAnimalWatcher.isAirOrPassable(world, pos);
    }

    @Override
    public void startExecuting() {
        this.digger.getEntityData().getCompoundTag("ICPM_Watcher").setBoolean("is_destroying_block", true);
    }

    @Override
    public boolean shouldContinueExecuting() {
        if (ICPMAnimalWatcher.isHoldingItemThatPreventsDigging(this.digger)) {
            return false;
        }
        if (ICPMAnimalWatcher.getDestroyPauseTicks(this.digger) > 0) {
            return ICPMAnimalWatcher.getDestroyPauseTicks(this.digger) != 1 || !this.couldGetCloserByPathing();
        }
        if (!ICPMAnimalWatcher.isDestroyingBlock(this.digger)) {
            return false;
        }
        BlockPos digging = ICPMAnimalWatcher.getDestroyBlockPos(this.digger);
        if (!ICPMAnimalWatcher.canDestroyBlock(this.digger, digging, true)) {
            return false;
        }
        EntityLivingBase target = this.digger.getAttackTarget();
        if (target == null) {
            return false;
        }
        if (this.digger.getPosition().equals(target.getPosition())) {
            return false;
        }
        return this.digger.ticksExisted % 10 != 0 || !this.canHitTargetByPathing();
    }

    @Override
    public void updateTask() {
        net.minecraft.nbt.NBTTagCompound t = this.digger.getEntityData().getCompoundTag("ICPM_Watcher");
        int pause = t.getInteger("destroy_pause_ticks");
        if (pause > 0) {
            t.setInteger("destroy_pause_ticks", pause - 1);
            return;
        }
        if (t.getInteger("destroy_block_cooloff") == 10) {
            this.digger.swingArm(net.minecraft.util.EnumHand.MAIN_HAND);
        }
        int cooloff = t.getInteger("destroy_block_cooloff") - 1;
        t.setInteger("destroy_block_cooloff", cooloff);
        if (cooloff > 0) {
            return;
        }
        t.setInteger("destroy_block_cooloff", ICPMAnimalWatcher.getCooloffForBlock(this.digger));
        ICPMAnimalWatcher.partiallyDestroyBlock(this.digger);
    }

    @Override
    public void resetTask() {
        ICPMAnimalWatcher.cancelBlockDestruction(this.digger);
    }
}
