package name.icpm.feature.combat;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFire;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import name.icpm.feature.cubic.EntityMiteMagmaCube;
import name.icpm.feature.mob.elemental.EntityEarthElemental;
import name.icpm.feature.mob.elemental.EntityFireElemental;

/**
 * R196「燃烧的生物会把周围点着」（{@code Entity.onEntityUpdate} 尾部，{@code Entity.java:517-538}）。
 *
 * <p>原文的骰子表：
 * <pre>
 * chance = this instanceof EntityFireElemental                          ? 0.05f
 *        : (this instanceof EntityEarthElemental &amp;&amp; isMagma())          ? 0.04f
 *        : (this instanceof EntityMagmaCube)                            ? 0.04f
 *        : (isBurning() ? (increased_chance_of_spreading_fire_countdown &gt; 0 ? 0.01f : 0.00125f)
 *                       : 0.0f);
 * </pre>
 * 中选后自脚下向上逐格（高度 = {@code (int)height + 1}）：
 * 空气格 1/10 概率且邻块可燃 → 直接放火，否则（仅最底层）融化脚下的方块；
 * 实心格先按 {@code tryToCatchBlockOnFire(..., 100, rand, 1)} 判能否点着，点不着就融化它。
 *
 * <p>1.12.2 映射：
 * <ul>
 *   <li>{@code BlockFire.abilityToCatchFire[blockID]} → Forge 的
 *       {@code Block.getFlammability(world, pos, face)}（同一张「多难点着」表）；</li>
 *   <li>{@code canNeighborBurn} → {@code Blocks.FIRE.canCatchFire(world, pos)}；</li>
 *   <li>{@code canLightningStrikeAt} → {@code world.isRainingAt(pos)}；</li>
 *   <li>{@code World.tryToMeltBlock} → {@link #melt}：R196 只有冰 / 雪层 / 雪块三个覆写者
 *       （{@code BlockIce:39-42}、{@code BlockSnow:97-105}、{@code BlockSnowBlock:29-32}）。</li>
 * </ul>
 *
 * <p>{@code increased_chance_of_spreading_fire_countdown}（{@code EntityLiving.java:112,261-262}）
 * 由 {@link ICPMFireSpreadCountdown} 承载：倒计时 &gt; 0 时燃烧生物走 0.01f 分支，
 * 唯一把它设成 100 的入口是 {@code EntityAIMoveToTree.java:55}（本端
 * {@code name.icpm.feature.mob.ai.ICPMAIMoveToTree}）。
 *
 * <p><b>调用顺序</b>：R196 的点燃判定在 {@code Entity.onEntityUpdate} 内（{@code super.onUpdate_()}），
 * 递减在 {@code EntityLiving.onUpdate_()} 里 {@code super.onUpdate_()} <b>之后</b>，
 * 即「先用当前值判定、再递减」。本端由 {@code ICPMSurroundingsIgniteMixin} 挂
 * {@code Entity.onEntityUpdate} TAIL，故把递减放在 {@code finally} 中，顺序与源码一致。
 */
public final class ICPMSurroundingsIgnite {

    private ICPMSurroundingsIgnite() {
    }

    public static void tick(Entity entity) {
        if (entity.world == null || entity.world.isRemote) {
            return;
        }
        try {
            ignite(entity);
        } finally {
            ICPMFireSpreadCountdown.decrement(entity);
        }
    }

    private static void ignite(Entity entity) {
        World world = entity.world;
        if (world == null || world.isRemote) {
            return;
        }
        float chance;
        if (entity instanceof EntityFireElemental) {
            chance = 0.05F;
        } else if (entity instanceof EntityEarthElemental && ((EntityEarthElemental) entity).isMagma()) {
            chance = 0.04F;
        } else if (entity instanceof EntityMiteMagmaCube
                || entity instanceof net.minecraft.entity.monster.EntityMagmaCube) {
            chance = 0.04F;
        } else if (entity.isBurning()) {
            // Entity.java:518：燃烧的 EntityLiving 在倒计时内把蔓延率从 0.00125 抬到 0.01
            chance = ICPMFireSpreadCountdown.get(entity) > 0 ? 0.01F : 0.00125F;
        } else {
            return;
        }
        if (entity.world.rand.nextFloat() >= chance) {
            return;
        }

        int x = MathHelper.floor(entity.posX);
        int y = MathHelper.floor(entity.posY);
        int z = MathHelper.floor(entity.posZ);
        int fireHeight = (int) entity.height + 1;
        for (int dy = 0; dy < fireHeight; ++dy) {
            BlockPos pos = new BlockPos(x, y + dy, z);
            if (world.isAirBlock(pos)) {
                if (entity.world.rand.nextInt(10) == 0 && Blocks.FIRE.canCatchFire(world, pos)) {
                    world.setBlockState(pos, Blocks.FIRE.getDefaultState());
                    continue;
                }
                if (dy != 0) {
                    continue;
                }
                // R196 getBlockRestingOn(0.1f)：脚下方块
                melt(world, new BlockPos(MathHelper.floor(entity.posX),
                        MathHelper.floor(entity.posY - 0.1D), MathHelper.floor(entity.posZ)));
                continue;
            }
            if (tryToCatchBlockOnFire(world, pos, 100, entity.world.rand, 1)) {
                continue;
            }
            melt(world, pos);
        }
    }

    /** R196 {@code BlockFire.tryToCatchBlockOnFire}（{@code BlockFire.java:189-209}）。 */
    private static boolean tryToCatchBlockOnFire(World world, BlockPos pos, int chance, Random rand, int fortune) {
        IBlockState state = world.getBlockState(pos);
        int ability = state.getBlock().getFlammability(world, pos, EnumFacing.UP);
        if (rand.nextInt(chance) >= ability) {
            return false;
        }
        boolean isTnt = state.getBlock() == Blocks.TNT;
        if (rand.nextInt(fortune + 10) < 5 && !world.isRainingAt(pos)) {
            int age = fortune + rand.nextInt(5) / 4;
            if (age > 15) {
                age = 15;
            }
            world.setBlockState(pos, Blocks.FIRE.getDefaultState().withProperty(BlockFire.AGE, age), 3);
        } else {
            world.setBlockToAir(pos);
        }
        if (isTnt) {
            // R196 BlockTNT.primeTnt(world, x, y, z, 1, null)：随机 fuse 20 + rand(20)
            EntityTNTPrimed tnt = new EntityTNTPrimed(world, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, null);
            tnt.setFuse(20 + rand.nextInt(20));
            world.spawnEntity(tnt);
        }
        return true;
    }

    /** R196 {@code Block.melt} 的三个覆写者。 */
    private static boolean melt(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block == Blocks.ICE) {
            return world.setBlockState(pos, Blocks.FLOWING_WATER.getDefaultState());
        }
        if (block == Blocks.SNOW_LAYER) {
            int layers = state.getValue(BlockSnow.LAYERS);
            if (layers <= 1) {
                return world.setBlockToAir(pos);
            }
            return world.setBlockState(pos, state.withProperty(BlockSnow.LAYERS, layers - 1), 3);
        }
        if (block == Blocks.SNOW) {
            return world.setBlockState(pos,
                    Blocks.SNOW_LAYER.getDefaultState().withProperty(BlockSnow.LAYERS, 6), 3);
        }
        return false;
    }
}
