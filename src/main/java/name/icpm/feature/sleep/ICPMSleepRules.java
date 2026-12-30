package name.icpm.feature.sleep;

import java.util.ArrayDeque;
import java.util.List;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.pathfinding.Path;
import net.minecraft.pathfinding.PathPoint;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;

import name.icpm.feature.curse.ICPMCurse;
import name.icpm.feature.curse.ICPMCurseManager;

/**
 * R196 的整套床规则（{@code EntityPlayerMP.tryToSleepInBedAt}、{@code EntityPlayer.onUpdate}、
 * {@code EntityPlayer.getHostileEntityNearBed}、{@code World.isOutdoors}）。
 *
 * <p>1.12.2 原版只有"夜里才能睡 + 8 格内有 {@code EntityMob} 就不能睡"，
 * MITE 换成了六道门，并把"怪"收窄成"能被寻路到床边的怪"：
 *
 * <pre>
 * EntityPlayerMP.java:1016-1039
 *   inBed / 死亡 / 非地表维度 → 静默返回
 *   getHostileEntityNearBed != null      → tile.bed.notSafe
 *   world.isOutdoors(x, y, z)            → tile.bed.notSheltered
 *   isStarving()                         → tile.bed.tooHungry
 *   !isAirOrPassableBlock(x, y+1, z)     → tile.bed.obstructed
 *   isPotionActive(poison)               → tile.bed.poisoned
 *   isHostileEntityDiggingNearBed        → tile.bed.mobsDigging
 * </pre>
 *
 * <p>另有两条常驻检查（{@code EntityPlayer.java:474-497}，睡梦中也生效）：
 * 附近出现能走到床边的敌对生物、僵尸在挖向床、或者饿到 nutrition 归零 —— 都会被直接叫醒
 * （{@code wakeMobs} / {@code wakeHungry}）。
 *
 * <p><b>平台取舍</b>：1.12.2 的僵尸只有"拆门"（{@code EntityAIBreakDoor}），没有 MITE 那种
 * 任意方块挖掘状态位 {@code is_destroying_block}，所以 {@link #isZombieBreakingNearBed} 退化为
 * "附近有会拆门的僵尸且它能寻路过来"；文案仍按 R196 的 {@code tile.bed.mobsDigging}。
 */
public final class ICPMSleepRules {

    /** R196 {@code getHostileEntityNearBed} 的搜索盒：水平 ±8、垂直 ±5。 */
    private static final double RANGE_H = 8.0D;
    private static final double RANGE_V = 5.0D;

    /** R196 {@code isOutdoors} 的展开半径（7×7 平面）。 */
    private static final int OUTDOOR_RADIUS = 3;

    private ICPMSleepRules() {
    }

    // ── 入睡判定 ───────────────────────────────────────────────────────────

    /**
     * 点床时判定。返回 {@code null} = 交给原版继续（含设出生点、置 sleeping 等），
     * 返回非 null = 拒绝入睡（调用方直接 {@code setReturnValue}）。
     *
     * <p>用 {@link EntityPlayer.SleepResult#OTHER_PROBLEM} 而不是 {@code NOT_SAFE}：
     * 1.12.2 的 {@code BlockBed} 只会给 {@code NOT_SAFE}/{@code NOT_POSSIBLE_NOW} 补发原版文案，
     * 我们要发 R196 自己的文案，必须走不发言的分支。
     */
    public static EntityPlayer.SleepResult checkBed(EntityPlayer player, BlockPos pos) {
        World world = player.world;
        // 原版对这三种情况已有等价返回（OTHER_PROBLEM / NOT_POSSIBLE_HERE），不重复处理。
        if (player.isPlayerSleeping() || !player.isEntityAlive()) {
            return null;
        }
        if (!world.provider.isSurfaceWorld()) {
            return null;
        }

        if (findHostileNearBed(player, pos) != null) {
            return reject(player, "tile.bed.notSafe");
        }
        if (isOutdoors(world, pos)) {
            return reject(player, "tile.bed.notSheltered");
        }
        if (isStarving(player)) {
            return reject(player, "tile.bed.tooHungry");
        }
        if (!isAirOrPassable(world, pos.up())) {
            return reject(player, "tile.bed.obstructed");
        }
        if (player.isPotionActive(MobEffects.POISON)) {
            return reject(player, "tile.bed.poisoned");
        }
        if (isZombieBreakingNearBed(player, pos)) {
            return reject(player, "tile.bed.mobsDigging");
        }
        // R196 的「失眠症」是在客户端打断 falling_asleep（EntityClientPlayerMP.java:109），
        // 服务端本来放行；1.12.2 睡觉是立刻跳到早晨，没有"入睡中"这个阶段可打断，
        // 只能在服务端拒绝。放在六道门之后，保证床本身不安全时先报床的问题。
        if (ICPMCurseManager.isCursed(player, ICPMCurse.CANNOT_SLEEP, true)) {
            return reject(player, "tile.bed.cursed");
        }
        return null;
    }

    private static EntityPlayer.SleepResult reject(EntityPlayer player, String key) {
        player.sendMessage(new TextComponentTranslation(key));
        return EntityPlayer.SleepResult.OTHER_PROBLEM;
    }

    // ── 睡梦中被打断 ───────────────────────────────────────────────────────

    /**
     * 每 tick 调（R196 {@code EntityPlayer.onUpdate} 里那段）。已睡着时按同一套判定叫醒玩家。
     *
     * <p>顺序与原文一致：附近怪 → 僵尸挖床 → 挨饿。原文唤醒后会转身面向那只怪
     * （{@code wakeUpPlayer(true, entity)}），1.12.2 的
     * {@code wakeUpPlayer(boolean, boolean, boolean)} 没有这个参数，属于平台缺口。
     */
    public static void tickSleeping(EntityPlayer player) {
        World world = player.world;
        if (world.isRemote || !player.isPlayerSleeping()) {
            return;
        }
        BlockPos bed = player.bedLocation;
        if (bed == null) {
            return;
        }
        if (findHostileNearBed(player, bed) != null) {
            player.sendMessage(new TextComponentTranslation("tile.bed.wakeMobs"));
            player.wakeUpPlayer(true, true, false);
            return;
        }
        if (isZombieBreakingNearBed(player, bed)) {
            player.sendMessage(new TextComponentTranslation("tile.bed.wakeMobs"));
            player.wakeUpPlayer(true, true, false);
            return;
        }
        if (isStarving(player)) {
            player.sendMessage(new TextComponentTranslation("tile.bed.wakeHungry"));
            player.wakeUpPlayer(true, true, false);
        }
    }

    // ── 判定零件 ───────────────────────────────────────────────────────────

    /** R196 {@code EntityPlayer.isStarving()} = {@code getNutrition() == 0}。 */
    private static boolean isStarving(EntityPlayer player) {
        return player.getFoodStats().getFoodLevel() <= 0;
    }

    /**
     * R196 {@code EntityPlayer.getHostileEntityNearBed}（{@code EntityPlayer.java:1305-1330}）：
     * 盒内 {@code IMob} 里，能寻路到床、且路径终点距床每轴 ≤1 的最近一只。
     *
     * <p>只认"能走到床边"的怪，是 MITE 和原版最大的区别 —— 隔墙的怪不算数。
     */
    public static EntityLiving findHostileNearBed(EntityPlayer player, BlockPos bed) {
        World world = player.world;
        AxisAlignedBB box = new AxisAlignedBB(
                bed.getX() - RANGE_H, bed.getY() - RANGE_V, bed.getZ() - RANGE_H,
                bed.getX() + RANGE_H, bed.getY() + RANGE_V, bed.getZ() + RANGE_H);
        List<EntityLiving> candidates = world.getEntitiesWithinAABB(EntityLiving.class, box);
        if (candidates.isEmpty()) {
            return null;
        }
        EntityLiving nearest = null;
        double nearestDistSq = 1000.0D;
        for (EntityLiving entity : candidates) {
            if (!(entity instanceof IMob)) {
                continue;
            }
            double distSq = bed.distanceSq(entity.posX, entity.posY, entity.posZ);
            if (nearest != null && distSq >= nearestDistSq) {
                continue;
            }
            Path path = entity.getNavigator().getPathToXYZ(bed.getX(), bed.getY(), bed.getZ());
            if (path == null) {
                continue;
            }
            PathPoint end = path.getFinalPathPoint();
            if (end == null) {
                continue;
            }
            if (Math.abs(end.x - bed.getX()) > 1 || Math.abs(end.y - bed.getY()) > 1
                    || Math.abs(end.z - bed.getZ()) > 1) {
                continue;
            }
            nearest = entity;
            nearestDistSq = distSq;
        }
        return nearest;
    }

    /**
     * R196 {@code isHostileEntityDiggingNearBed}（{@code EntityPlayer.java:1331-1349}）的近似。
     *
     * <p>原文读僵尸的 {@code is_destroying_block}；1.12.2 只有 {@code EntityAIBreakDoor}
     * 且破坏进度字段是私有的（生产环境还要过 SRG），拿不到可靠的"正在挖"信号。
     * 这里退化成"附近有设置了拆门的僵尸，并且它能寻路到床"，语义是"有僵尸正朝床拆过来"。
     */
    private static boolean isZombieBreakingNearBed(EntityPlayer player, BlockPos bed) {
        World world = player.world;
        AxisAlignedBB box = new AxisAlignedBB(
                bed.getX() - RANGE_H, bed.getY() - RANGE_V, bed.getZ() - RANGE_H,
                bed.getX() + RANGE_H, bed.getY() + RANGE_V, bed.getZ() + RANGE_H);
        List<EntityLiving> candidates = world.getEntitiesWithinAABB(EntityLiving.class, box);
        for (EntityLiving entity : candidates) {
            if (!(entity instanceof EntityZombie)) {
                continue;
            }
            EntityZombie zombie = (EntityZombie) entity;
            if (!zombie.isBreakDoorsTaskSet()) {
                continue;
            }
            if (zombie.getNavigator().getPathToXYZ(bed.getX(), bed.getY(), bed.getZ()) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * R196 {@code World.isAirOrPassableBlock(x, y, z, include_liquid = false)}。
     *
     * <p>原文：超出 0..255 视为空气；区块未加载视为不可通行；方块为空可通行；
     * 液体在 {@code include_liquid = false} 时不可通行；其余看 {@code block.isSolid}。
     */
    public static boolean isAirOrPassable(World world, BlockPos pos) {
        return isAirOrPassable(world, pos, false);
    }

    /** 同上，{@code includeLiquid = true} 时液体也算可通行（R196 AI 找落点时用）。 */
    public static boolean isAirOrPassable(World world, BlockPos pos, boolean includeLiquid) {
        if (pos.getY() < 0 || pos.getY() > 255) {
            return true;
        }
        if (!world.isBlockLoaded(pos)) {
            return false;
        }
        IBlockState state = world.getBlockState(pos);
        Material material = state.getMaterial();
        if (material == Material.AIR) {
            return true;
        }
        if (!includeLiquid && material.isLiquid()) {
            return false;
        }
        return !material.isSolid();
    }

    /**
     * R196 {@code World.isOutdoors(x, y, z)}。
     *
     * <p>原文在 7×7 平面内从这个格子出发，只顺着"可通行"的格子向四周扩散，
     * 任何一格只要 {@code getPrecipitationHeight(x, z) <= y}（头顶直通天空）就判定为露天。
     * 先单独看正上方 1、2 格（{@code initial_call} 分支），再走平面扩散。
     *
     * <p>这套判定的意义：MITE 里"露天睡觉"是被禁止的，你必须给自己盖个真正的屋顶，
     * 而不是头顶放一块随便的方块（斜上方漏光一样算露天）。
     */
    public static boolean isOutdoors(World world, BlockPos pos) {
        return isOutdoors(world, pos, true);
    }

    private static boolean isOutdoors(World world, BlockPos pos, boolean initialCall) {
        if (!world.provider.hasSkyLight()) {
            return false;
        }
        if (initialCall) {
            BlockPos up1 = pos.up();
            if (isAirOrPassable(world, up1)) {
                if (isOutdoors(world, up1, false)) {
                    return true;
                }
                BlockPos up2 = pos.up(2);
                if (isAirOrPassable(world, up2) && isOutdoors(world, up2, false)) {
                    return true;
                }
            }
        }
        return floodToSky(world, pos.getX(), pos.getY(), pos.getZ());
    }

    /** 7×7 平面内的连通扩散（R196 那串手写 {@code check_block[]} 的等价写法）。 */
    private static boolean floodToSky(World world, int cx, int cy, int cz) {
        int side = OUTDOOR_RADIUS * 2 + 1;
        boolean[][] seen = new boolean[side][side];
        ArrayDeque<int[]> queue = new ArrayDeque<int[]>();
        seen[OUTDOOR_RADIUS][OUTDOOR_RADIUS] = true;
        queue.add(new int[]{0, 0});
        while (!queue.isEmpty()) {
            int[] cur = queue.poll();
            int dx = cur[0];
            int dz = cur[1];
            BlockPos here = new BlockPos(cx + dx, cy, cz + dz);
            if (world.getPrecipitationHeight(here).getY() <= cy) {
                return true;
            }
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    if (ox == 0 && oz == 0) {
                        continue;
                    }
                    int nx = dx + ox;
                    int nz = dz + oz;
                    if (nx < -OUTDOOR_RADIUS || nx > OUTDOOR_RADIUS
                            || nz < -OUTDOOR_RADIUS || nz > OUTDOOR_RADIUS) {
                        continue;
                    }
                    if (seen[nx + OUTDOOR_RADIUS][nz + OUTDOOR_RADIUS]) {
                        continue;
                    }
                    if (!isAirOrPassable(world, new BlockPos(cx + nx, cy, cz + nz))) {
                        continue;
                    }
                    seen[nx + OUTDOOR_RADIUS][nz + OUTDOOR_RADIUS] = true;
                    queue.add(new int[]{nx, nz});
                }
            }
        }
        return false;
    }
}
