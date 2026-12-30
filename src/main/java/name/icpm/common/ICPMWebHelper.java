package name.icpm.common;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * R196 {@code EntityPlayer.isUpperBodyInWeb}（EntityPlayer.java:2762-2764）：
 * 包围盒从 脚+1.0 到顶部 范围内有蜘蛛网材质（isMaterialInBB）。
 * 被网缠住上半身时禁止取出合成产物（SlotCrafting.canPlayerCraftItem:186）。
 *
 * <p>1.20.1 移植：纯 NBT 无关判定，不依赖 DataComponents。
 */
public final class ICPMWebHelper {
    private ICPMWebHelper() {}

    public static boolean isUpperBodyInWeb(Player player) {
        if (player == null) {
            return false;
        }
        AABB bb = player.getBoundingBox();
        Level level = player.level();
        if (level == null) {
            return false;
        }
        int minX = (int) Math.floor(bb.minX);
        int maxX = (int) Math.floor(bb.maxX);
        int minZ = (int) Math.floor(bb.minZ);
        int maxZ = (int) Math.floor(bb.maxZ);
        int minY = (int) Math.floor(player.getY() + 1.0);
        int maxY = (int) Math.floor(bb.maxY);
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockState state = level.getBlockState(new BlockPos(x, y, z));
                    if (state.is(Blocks.COBWEB)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
