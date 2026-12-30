package name.icpm.feature.underworld;

import net.minecraft.block.Block;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * 地下世界传送门的逻辑层（点燃 + 传送 + 自动配对门）。
 *
 * <p>对应 R196 {@code BlockPortal.tryToCreatePortal_} 与 {@code onEntityCollidedWithBlock}（1.12.2 钩子名为
 * {@code onEntityCollision}）。本类不挂钩原版，仅由自定义 {@link ICPMUnderworldPortal} 与打火石交互事件驱动。
 *
 * <p>坐标法则（与主树 ICPMPortalHandler 一致）：主世界↔地下世界按 ÷8/×8 缩放，
 * 复用配对门则落回原坐标，避免反复新建。
 */
public final class ICPMUnderworldPortalHandler {

    private static final Logger LOGGER = LogManager.getLogger("ICPM-Portal");

    /** 主世界↔地下世界坐标缩放（类比地狱门 ÷8/×8）。 */
    private static final int SCALE = 8;

    /** 自动配对门搜索半径（方块）。 */
    private static final int SEARCH_RADIUS = 16;

    /** 传送后冷却（tick），避免落点恰在门内被原路弹回。 */
    private static final int COOLDOWN = 80;

    private ICPMUnderworldPortalHandler() {
    }

    // ===================== 点燃：打火石/火焰弹 在黑曜石框架内生成传送门 =====================

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player == null || player.world.isRemote) {
            return;
        }
        ItemStack held = event.getItemStack();
        if (held == null || held.getItem() == null) {
            return;
        }
        if (held.getItem() != Items.FLINT_AND_STEEL && held.getItem() != Items.FIRE_CHARGE) {
            return;
        }
        World world = event.getWorld();
        BlockPos pos = event.getPos();
        if (world.getBlockState(pos).getBlock() != Blocks.OBSIDIAN) {
            return;
        }
        if (tryCreatePortal(world, pos)) {
            LOGGER.info("[ICPM-Portal] 在 {} 生成地下世界传送门", pos);
        }
    }

    /**
     * 尝试在点燃的黑曜石方块处生成传送门。方位固定为 X-Y 平面、Z 单薄的 4×5 框架（内部 2×3）。
     * 点燃点必须是框架四角之一；逐角尝试（R196 tryToCreatePortal_ 的框架判定）。
     *
     * @return 成功生成返回 true
     */
    private static boolean tryCreatePortal(World world, BlockPos clicked) {
        int x = clicked.getX();
        int y = clicked.getY();
        int z = clicked.getZ();
        // 四个角相对「内部左下角」的偏移：(-1,-1)/(2,-1)/(-1,3)/(2,3)
        int[][] corners = {{-1, -1}, {2, -1}, {-1, 3}, {2, 3}};
        for (int[] c : corners) {
            int ix = x + c[0];
            int iy = y + c[1];
            if (isValidFrame(world, ix, iy, z)) {
                for (int dx = 0; dx < 2; dx++) {
                    for (int dy = 0; dy < 3; dy++) {
                        world.setBlockState(new BlockPos(ix + dx, iy + dy, z),
                                ICPMUnderworldPortal.INSTANCE.getDefaultState(), 3);
                    }
                }
                return true;
            }
        }
        return false;
    }

    /** 校验 X-Y 平面、Z=给定值 的 4×5 黑曜石框架（内部 2×3 须为空/火）。 */
    private static boolean isValidFrame(World world, int ix, int iy, int z) {
        // 底部 / 顶部 两排
        for (int dx = -1; dx <= 2; dx++) {
            if (!isObsidian(world, ix + dx, iy - 1, z)) return false; // 底排
            if (!isObsidian(world, ix + dx, iy + 3, z)) return false; // 顶排
        }
        // 左右两列
        for (int dy = 0; dy < 3; dy++) {
            if (!isObsidian(world, ix - 1, iy + dy, z)) return false; // 左列
            if (!isObsidian(world, ix + 2, iy + dy, z)) return false; // 右列
        }
        // 内部 2×3 须为空气或火（可点燃）
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 3; dy++) {
                if (!isClear(world, ix + dx, iy + dy, z)) return false;
            }
        }
        return true;
    }

    private static boolean isObsidian(World world, int x, int y, int z) {
        return world.getBlockState(new BlockPos(x, y, z)).getBlock() == Blocks.OBSIDIAN;
    }

    private static boolean isClear(World world, int x, int y, int z) {
        Block b = world.getBlockState(new BlockPos(x, y, z)).getBlock();
        return b == Blocks.AIR || b == Blocks.FIRE;
    }

    // ===================== 传送 =====================

    /**
     * 玩家触碰传送门 → 计算目的地维度与落点，必要时自动创建配对门，然后切换维度。
     * 仅服务端触发（方块侧已过滤）。
     */
    public static void tryTeleport(EntityPlayerMP player, BlockPos portalPos) {
        if (player.world.isRemote) {
            return;
        }
        if (player.timeUntilPortal > 0) {
            return;
        }
        int targetDim = (player.dimension == ICPMUnderworldDimension.DIMENSION_ID)
                ? 0
                : ICPMUnderworldDimension.DIMENSION_ID;

        MinecraftServer server = player.server;
        if (server == null) {
            return;
        }
        WorldServer targetWorld = server.getWorld(targetDim);
        if (targetWorld == null) {
            LOGGER.warn("[ICPM-Portal] 目标维度 {} 不存在，无法传送", targetDim);
            return;
        }

        int srcX = MathHelper.floor(player.posX);
        int srcZ = MathHelper.floor(player.posZ);
        int destX;
        int destZ;
        if (targetDim == ICPMUnderworldDimension.DIMENSION_ID) {
            destX = Math.floorDiv(srcX, SCALE);   // 主世界 → 地下世界：÷8
            destZ = Math.floorDiv(srcZ, SCALE);
        } else {
            destX = srcX * SCALE;                 // 地下世界 → 主世界：×8
            destZ = srcZ * SCALE;
        }

        int[] safe = findOrCreatePairedPortal(targetWorld, destX, destZ);
        if (safe == null) {
            LOGGER.warn("[ICPM-Portal] 目标维度 {} 未找到安全落点", targetDim);
            return;
        }

        player.timeUntilPortal = COOLDOWN;
        player.setPositionAndUpdate(safe[0] + 0.5, safe[1], safe[2] + 0.5);
        if (player.dimension != targetDim) {
            player.changeDimension(targetDim);
        }
        LOGGER.info("[ICPM-Portal] 玩家 {} 传送至维度 {}，落点 ({}, {}, {})",
                player.getName(), targetDim, safe[0], safe[1], safe[2]);
    }

    /**
     * 在 (x,z) 附近查找已存在的配对传送门；找不到则在落点处新建黑曜石框架 + 传送门方块。
     * 返回站立坐标 {x, feetY, z}（feetY 为传送门最底行方块，脚下即黑曜石地板）。
     */
    private static int[] findOrCreatePairedPortal(WorldServer world, int x, int z) {
        int[] existing = findExistingPortal(world, x, z);
        if (existing != null) {
            return existing;
        }
        return createPortal(world, x, z);
    }

    /** 在 (x,z) 周围 ±SEARCH_RADIUS、全高度扫描既有传送门方块，返回其最底行坐标。 */
    private static int[] findExistingPortal(WorldServer world, int x, int z) {
        Block portal = ICPMUnderworldPortal.INSTANCE;
        int top = (world.provider.getDimensionType() == ICPMUnderworldDimension.DIMENSION_TYPE) ? 250 : 255;
        int bottom = 4;
        for (int cx = x - 1; cx <= x + 1; cx++) {
            for (int y = top; y >= bottom; y--) {
                if (world.getBlockState(new BlockPos(cx, y, z)).getBlock() == portal) {
                    int by = y;
                    while (by > bottom && world.getBlockState(new BlockPos(cx, by - 1, z)).getBlock() == portal) {
                        by--;
                    }
                    return new int[]{cx, by, z};
                }
            }
        }
        return null;
    }

    /**
     * 在 (x,z) 处新建标准黑曜石框架（4×5、内部 2×3，X-Y 平面、Z 单薄）+ 传送门方块。
     * 先在落点附近向下找「实心地表 + 上方 3 格空气」作为内部底，再凿出 3 深空气袋，
     * 避免地下世界实心岩层把门埋住。
     */
    private static int[] createPortal(WorldServer world, int x, int z) {
        boolean isUnderworld = world.provider.getDimensionType() == ICPMUnderworldDimension.DIMENSION_TYPE;
        int topScan = isUnderworld ? 124 : 255;
        int bottomScan = isUnderworld ? 10 : 4;

        int interiorBottom = -1;
        for (int y = topScan; y >= bottomScan; y--) {
            if (isSolid(world, x, y, z)
                    && isClear(world, x, y + 1, z)
                    && isClear(world, x, y + 2, z)
                    && isClear(world, x, y + 3, z)) {
                interiorBottom = y + 1; // 站在实心块上方的第一格
                break;
            }
        }
        if (interiorBottom < 0) {
            // 兜底：强行在 y=64 附近开凿
            interiorBottom = 64;
            if (!isClear(world, x, interiorBottom, z)) {
                world.setBlockState(new BlockPos(x, interiorBottom, z), Blocks.AIR.getDefaultState(), 3);
            }
            if (!isClear(world, x, interiorBottom + 1, z)) {
                world.setBlockState(new BlockPos(x, interiorBottom + 1, z), Blocks.AIR.getDefaultState(), 3);
            }
        }

        int floorY = interiorBottom - 1;     // 黑曜石底排
        int topY = interiorBottom + 3;       // 黑曜石顶排

        IBlockState obsidian = Blocks.OBSIDIAN.getDefaultState();
        IBlockState portal = ICPMUnderworldPortal.INSTANCE.getDefaultState();

        // 凿出 3 深空气袋（X∈[x-1,x+2], Y∈[floorY,topY], Z∈[z-1,z+1]）
        for (int dx = -1; dx <= 2; dx++) {
            for (int dy = floorY; dy <= topY; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    world.setBlockState(new BlockPos(x + dx, dy, z + dz), Blocks.AIR.getDefaultState(), 2);
                }
            }
        }
        // 黑曜石框架
        for (int dx = -1; dx <= 2; dx++) {
            world.setBlockState(new BlockPos(x + dx, floorY, z), obsidian, 3); // 底排
            world.setBlockState(new BlockPos(x + dx, topY, z), obsidian, 3);   // 顶排
        }
        for (int dy = 0; dy < 3; dy++) {
            world.setBlockState(new BlockPos(x - 1, interiorBottom + dy, z), obsidian, 3); // 左列
            world.setBlockState(new BlockPos(x + 2, interiorBottom + dy, z), obsidian, 3);  // 右列
        }
        // 内部 2×3 传送门
        for (int dx = 0; dx < 2; dx++) {
            for (int dy = 0; dy < 3; dy++) {
                world.setBlockState(new BlockPos(x + dx, interiorBottom + dy, z), portal, 3);
            }
        }

        LOGGER.info("[ICPM-Portal] 在维度 {} 新建配对门于 ({}, {}, {})", world.provider.getDimensionType(), x, interiorBottom, z);
        return new int[]{x, interiorBottom, z};
    }

    private static boolean isSolid(World world, int x, int y, int z) {
        IBlockState s = world.getBlockState(new BlockPos(x, y, z));
        return s.getBlock() != Blocks.AIR && s.getMaterial().isSolid();
    }
}
