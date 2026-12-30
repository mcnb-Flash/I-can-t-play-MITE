package name.icpm.mixin;

import name.icpm.ICPMBlocks;
import name.icpm.block.HellPortalBlock;
import name.icpm.block.ICPMAbstractPortalBlock;
import name.icpm.block.ReturnPortalBlock;
import name.icpm.block.UnderworldPortalBlock;
import name.icpm.common.ICPMPortalHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * R196 打火石——右键黑曜石造 ICPM 三种传送门 + 右键非黑曜石放置火花（spark）。
 *
 * <p>判决源 ItemFlintAndSteel.onItemUse / onItemRightClick（R196）。1.20.1 适配要点：
 * <ul>
 *   <li>{@code name.icpm.ICPM.SPARK} → {@code ICPMBlocks.SPARK}（注册表对象，Java 走 .INSTANCE.getSPARK().get()）</li>
 *   <li>传送门 AXIS 属性在 {@link ICPMAbstractPortalBlock#AXIS}（companion @JvmField，静态可引用）</li>
 *   <li>{@code ItemStack.hurtAndBreak} 第三参在 1.20.1 是 Consumer（非 EquipmentSlot），改用 broadcastBreakEvent</li>
 *   <li>{@code BlockPos.betweenClosed} / {@code setBlockAndUpdate} / {@code Level.getRandom} 均存在</li>
 * </ul>
 */
@Mixin(FlintAndSteelItem.class)
public class FlintAndSteelForgeMixin {

    private static final Logger LOGGER = LoggerFactory.getLogger("ICPM-Portal");

    private static final int MAX_WIDTH = 21;
    private static final int MIN_WIDTH = 2;
    private static final int MIN_HEIGHT = 3;
    private static final int MAX_HEIGHT = 21;

    @Inject(method = "useOn", at = @At("HEAD"), cancellable = true)
    private void icpm$onUseOn(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();

        if (level.isClientSide()) {
            return;
        }

        if (!level.getBlockState(pos).is(Blocks.OBSIDIAN)) {
            icpm$handleSpark(context, cir);
            return;
        }

        BlockPos seed = pos.relative(context.getClickedFace());
        PortalFrame frame = icpm$findPortalFrame(level, pos, seed);
        if (frame == null) {
            return;
        }

        Block portalBlock = icpm$determinePortalBlock(level, frame);
        if (portalBlock == null) {
            return;
        }

        icpm$fillPortal(level, frame, portalBlock);

        level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);

        ItemStack stack = context.getItemInHand();
        if (context.getPlayer() != null) {
            Player player = context.getPlayer();
            stack.hurtAndBreak(1, player, (p) -> p.broadcastBreakEvent(EquipmentSlot.MAINHAND));
        }

        LOGGER.info("ICPM-Portal: created {} at {} axis={}", portalBlock, frame.minPos, frame.axis);
        cir.setReturnValue(InteractionResult.SUCCESS);
    }

    private Block icpm$determinePortalBlock(Level level, PortalFrame frame) {
        ResourceKey<Level> dim = level.dimension();
        int bottomY = frame.minPos.getY();

        if (dim.equals(Level.OVERWORLD)) {
            if (bottomY < -55) {
                LOGGER.info("ICPM-Portal: overworld Y={} (<-55), underworld portal", bottomY);
                return ICPMBlocks.INSTANCE.getUNDERWORLD_PORTAL().get();
            }
            LOGGER.info("ICPM-Portal: overworld Y={} (>= -55), return portal", bottomY);
            return ICPMBlocks.INSTANCE.getRETURN_PORTAL().get();
        } else if (dim.equals(ICPMPortalHandler.INSTANCE.getUNDERWORLD_KEY())) {
            if (icpm$isOnMantle(level, frame) && bottomY < -55) {
                LOGGER.info("ICPM-Portal: underworld Y={} (< -55) on mantle, hell portal", bottomY);
                return ICPMBlocks.INSTANCE.getHELL_PORTAL().get();
            }
            LOGGER.info("ICPM-Portal: underworld Y={} (not both conditions), underworld return portal at any Y", bottomY);
            return ICPMBlocks.INSTANCE.getUNDERWORLD_PORTAL().get();
        } else if (dim.equals(Level.NETHER)) {
            LOGGER.info("ICPM-Portal: nether, hell portal (no condition check)");
            return ICPMBlocks.INSTANCE.getHELL_PORTAL().get();
        }
        return null;
    }

    private boolean icpm$isOnMantle(Level level, PortalFrame frame) {
        Block mantle = ICPMBlocks.INSTANCE.getMANTLE().get();
        if (mantle == null) {
            return false;
        }
        BlockPos a = frame.minPos.below().below();
        BlockPos b = frame.minPos.relative(frame.rightDir, frame.width - 1).below().below();
        BlockPos center = frame.minPos.relative(frame.rightDir, frame.width / 2).below().below();
        return level.getBlockState(a).is(mantle)
                || level.getBlockState(b).is(mantle)
                || level.getBlockState(center).is(mantle);
    }

    private void icpm$fillPortal(Level level, PortalFrame frame, Block portalBlock) {
        BlockState portalState = portalBlock.defaultBlockState();
        if (portalBlock instanceof UnderworldPortalBlock) {
            portalState = portalState.setValue(ICPMAbstractPortalBlock.AXIS, frame.axis);
        } else if (portalBlock instanceof ReturnPortalBlock) {
            portalState = portalState.setValue(ICPMAbstractPortalBlock.AXIS, frame.axis);
        } else if (portalBlock instanceof HellPortalBlock) {
            portalState = portalState.setValue(ICPMAbstractPortalBlock.AXIS, frame.axis);
        }
        BlockPos corner = frame.minPos.relative(Direction.UP, frame.height - 1).relative(frame.rightDir, frame.width - 1);
        for (BlockPos fillPos : BlockPos.betweenClosed(frame.minPos, corner)) {
            level.setBlockAndUpdate(fillPos, portalState);
        }
    }

    // ===================== R196 ItemFlintAndSteel.onItemRightClick（火花） =====================

    private void icpm$handleSpark(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState clicked = level.getBlockState(pos);

        // 营火/蜡烛（1.6.4 不存在）→ 交回原版 FlintAndSteelItem.useOn
        if (CampfireBlock.canLight(clicked) || CandleBlock.canLight(clicked) || CandleCakeBlock.canLight(clicked)) {
            return;
        }

        BlockPos sparkPos = pos.relative(context.getClickedFace());
        if (!level.getBlockState(sparkPos).isAir()) {
            return;
        }

        Player player = context.getPlayer();
        if (player != null
                && !(level.mayInteract(player, sparkPos)
                     && player.mayUseItemAt(sparkPos, context.getClickedFace(), context.getItemInHand()))) {
            return;
        }

        level.setBlock(sparkPos, ICPMBlocks.INSTANCE.getSPARK().get().defaultBlockState(), 11);

        level.playSound(null, sparkPos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1.0F,
                level.getRandom().nextFloat() * 0.4F + 0.8F);
        ItemStack stack = context.getItemInHand();
        if (player != null) {
            EquipmentSlot slot = context.getHand() == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
            stack.hurtAndBreak(1, player, (p) -> p.broadcastBreakEvent(slot));
        }
        cir.setReturnValue(InteractionResult.SUCCESS);
    }

    // ===================== PortalShape-style frame detection (ported, FRAME = obsidian) =====================

    private static boolean icpm$isEmpty(BlockState s) {
        return s.isAir() || s.is(BlockTags.FIRE)
                || s.getBlock() instanceof UnderworldPortalBlock
                || s.getBlock() instanceof ReturnPortalBlock
                || s.getBlock() instanceof HellPortalBlock
                || s.is(Blocks.NETHER_PORTAL);
    }

    private static boolean icpm$isFrame(BlockState s) {
        return s.is(Blocks.OBSIDIAN);
    }

    private static int icpm$distanceUntilEdge(Level level, BlockPos pos, Direction dir) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int i = 0; i <= MAX_WIDTH; i++) {
            m.set(pos).move(dir, i);
            BlockState s = level.getBlockState(m);
            if (!icpm$isEmpty(s)) {
                return icpm$isFrame(s) ? i : 0;
            }
            BlockState below = level.getBlockState(m.move(Direction.DOWN));
            if (!icpm$isFrame(below)) {
                break;
            }
        }
        return 0;
    }

    private static BlockPos icpm$calculateBottomLeft(Level level, BlockPos pos, Direction rightDir) {
        int i = Math.max(level.getMinBuildHeight(), pos.getY() - 21);
        BlockPos p = pos;
        while (p.getY() > i && icpm$isEmpty(level.getBlockState(p.below()))) {
            p = p.below();
        }
        Direction opposite = rightDir.getOpposite();
        int j = icpm$distanceUntilEdge(level, p, opposite) - 1;
        if (j < 0) {
            return null;
        }
        return p.relative(opposite, j);
    }

    private static int icpm$calculateWidth(Level level, BlockPos bottomLeft, Direction rightDir) {
        int i = icpm$distanceUntilEdge(level, bottomLeft, rightDir);
        return i >= MIN_WIDTH && i <= MAX_WIDTH ? i : 0;
    }

    private static boolean icpm$hasTopFrame(Level level, BlockPos bottomLeft, Direction rightDir, int width, int height) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int k = 0; k < width; k++) {
            m.set(bottomLeft).move(Direction.UP, height).move(rightDir, k);
            if (!icpm$isFrame(level.getBlockState(m))) {
                return false;
            }
        }
        return true;
    }

    private static int icpm$calculateHeight(Level level, BlockPos bottomLeft, Direction rightDir, int width) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int j = 0; j < MAX_HEIGHT; j++) {
            m.set(bottomLeft).move(Direction.UP, j).move(rightDir, -1);
            if (!icpm$isFrame(level.getBlockState(m))) {
                return j;
            }
            m.set(bottomLeft).move(Direction.UP, j).move(rightDir, width);
            if (!icpm$isFrame(level.getBlockState(m))) {
                return j;
            }
            for (int k = 0; k < width; k++) {
                BlockPos ip = bottomLeft.relative(Direction.UP, j).relative(rightDir, k);
                if (!icpm$isEmpty(level.getBlockState(ip))) {
                    return j;
                }
            }
        }
        return MAX_HEIGHT;
    }

    private static PortalFrame icpm$findShapeAt(Level level, BlockPos seed, Direction.Axis axis) {
        Direction rightDir = axis == Direction.Axis.X ? Direction.WEST : Direction.SOUTH;
        BlockPos bottomLeft = icpm$calculateBottomLeft(level, seed, rightDir);
        if (bottomLeft == null) {
            return null;
        }
        int width = icpm$calculateWidth(level, bottomLeft, rightDir);
        if (width == 0) {
            return null;
        }
        int height = icpm$calculateHeight(level, bottomLeft, rightDir, width);
        if (height < MIN_HEIGHT || height > MAX_HEIGHT) {
            return null;
        }
        if (!icpm$hasTopFrame(level, bottomLeft, rightDir, width, height)) {
            return null;
        }
        return new PortalFrame(axis, rightDir, bottomLeft, width, height);
    }

    private static boolean icpm$seedTouchesFrame(PortalFrame frame, BlockPos seed, BlockPos clickedObsidian) {
        BlockPos corner = frame.minPos.relative(frame.rightDir, frame.width - 1).relative(Direction.UP, frame.height - 1);
        int minX = Math.min(frame.minPos.getX(), corner.getX());
        int maxX = Math.max(frame.minPos.getX(), corner.getX());
        int minY = Math.min(frame.minPos.getY(), corner.getY());
        int maxY = Math.max(frame.minPos.getY(), corner.getY());
        int minZ = Math.min(frame.minPos.getZ(), corner.getZ());
        int maxZ = Math.max(frame.minPos.getZ(), corner.getZ());
        if (seed.getX() < minX || seed.getX() > maxX) return false;
        if (seed.getY() < minY || seed.getY() > maxY) return false;
        if (seed.getZ() < minZ || seed.getZ() > maxZ) return false;
        if (clickedObsidian.getX() < minX - 1 || clickedObsidian.getX() > maxX + 1) return false;
        if (clickedObsidian.getY() < minY - 1 || clickedObsidian.getY() > maxY + 1) return false;
        if (clickedObsidian.getZ() < minZ - 1 || clickedObsidian.getZ() > maxZ + 1) return false;
        return true;
    }

    private PortalFrame icpm$findPortalFrame(Level level, BlockPos clickedObsidian, BlockPos primarySeed) {
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            PortalFrame f = icpm$findShapeAt(level, primarySeed, axis);
            if (f != null && icpm$seedTouchesFrame(f, primarySeed, clickedObsidian)) {
                return f;
            }
        }
        for (Direction dir : Direction.values()) {
            BlockPos candidate = clickedObsidian.relative(dir);
            if (!icpm$isEmpty(level.getBlockState(candidate))) {
                continue;
            }
            for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
                PortalFrame f = icpm$findShapeAt(level, candidate, axis);
                if (f != null && icpm$seedTouchesFrame(f, candidate, clickedObsidian)) {
                    return f;
                }
            }
        }
        return null;
    }

    private static final class PortalFrame {
        final Direction.Axis axis;
        final Direction rightDir;
        final BlockPos minPos;
        final int width;
        final int height;

        PortalFrame(Direction.Axis axis, Direction rightDir, BlockPos minPos, int width, int height) {
            this.axis = axis;
            this.rightDir = rightDir;
            this.minPos = minPos;
            this.width = width;
            this.height = height;
        }
    }
}
