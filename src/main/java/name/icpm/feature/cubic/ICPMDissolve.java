package name.icpm.feature.cubic;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockDaylightDetector;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockEnchantmentTable;
import net.minecraft.block.BlockFence;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockHopper;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockLilyPad;
import net.minecraft.block.BlockMelon;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.BlockPistonExtension;
import net.minecraft.block.BlockPumpkin;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRedstoneDiode;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockSkull;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.BlockTripWireHook;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 方块溶解体系（胃蛋白酶 / 酸液）的 1.12.2 移植。
 *
 * <p><b>判决源</b>：{@code Block.java:2390-2434}（{@code getDissolvePeriod}）、
 * {@code Material.java:639-720}（材质 acid/pepsin 标志）、
 * {@code World.java:1130-1156}（{@code destroyBlockWithoutDroppingItem}）。</p>
 *
 * <p>这不是逐方块表，而是「材质标志 + 少量 instanceof 白名单」的集中判定。返回三档：
 * <ul>
 *   <li>{@link #INSTANT}（0）——立刻溶解；</li>
 *   <li>{@code > 0} —— 逐步溶解，值是所需 tick 数（R196 里 400 = 20 秒）；</li>
 *   <li>{@link #NEVER}（-1）——溶解不了。</li>
 * </ul>
 *
 * <p><b>材质映射口径</b>：R196 的 {@code Material} 粒度远细于 1.12.2（它有 leather/meat/pie 等
 * 十几个食物材质，以及 copper/silver/mithril 等金属材质）。1.12.2 只有 36 个材质常量，
 * 下列映射按「R196 材质语义 → 1.12.2 最接近的材质」逐条对齐，无法对齐的少数方块单独特判
 * （金块、硬化黏土——见 {@link #isHarmedByAcid}）。</p>
 *
 * <p><b>R196 材质 acid 默认是 true</b>（{@code Material.java:135}），只有
 * {@code setLiquid} / {@code setRockyMineral} / {@code setMetal(false)} / 雪 / 传送门 / 透明
 * 这几类被置 false。这与「默认抗酸、少数怕酸」的直觉相反，照抄即可。</p>
 */
public final class ICPMDissolve {

    /** 溶解不了。 */
    public static final int NEVER = -1;
    /** 立刻溶解。 */
    public static final int INSTANT = 0;
    /** 逐步溶解时的 tick 数（R196 里唯一使用的非零值，20 秒）。 */
    public static final int GRADUAL = 400;

    /** 溶解介质：R196 {@code DamageSource.pepsin} / {@code DamageSource.acid}。 */
    public enum Type {
        /** 胃蛋白酶：只吃生物制品（布、地毯、蛋糕、蛛网、皮革、肉、汤……）。 */
        PEPSIN,
        /** 酸液：吃木头/泥土/植物等，抗岩石矿物与贵金属。 */
        ACID
    }

    private ICPMDissolve() {
    }

    // ------------------------------------------------------------------
    // 材质标志
    // ------------------------------------------------------------------

    /**
     * R196 {@code Material.isHarmedByPepsin()}：{@code Material.java:269}。
     *
     * <p>R196 里置位的方块材质只有 cloth / carpet / cake / web（其余 leather/meat/pie/cheese/
     * feather/silk 等是物品材质，1.12.2 没有对应方块材质）。</p>
     */
    public static boolean isHarmedByPepsin(IBlockState state) {
        Material m = state.getMaterial();
        return m == Material.CLOTH || m == Material.CARPET || m == Material.CAKE || m == Material.WEB;
    }

    /**
     * R196 {@code Material.isHarmedByAcid()}：{@code Material.java:273}，默认 true。
     *
     * <p>R196 置 false 的方块材质：rocky mineral（stone/obsidian/flint/netherrack/glass/quartz/
     * emerald/diamond/redstone/redstone_light/coral/glowstone/lapis）、{@code setMetal(false)}
     * （gold/mithril/adamantium）、liquid（water/lava）、snow/crafted_snow、portal、transparent
     * （air/fire）。</p>
     *
     * <p><b>两处必须特判</b>：1.12.2 把金块与铁块都归到 {@link Material#IRON}，但 R196 里
     * 金抗酸、铁怕酸；1.12.2 把硬化黏土归到 {@link Material#ROCK}，而 R196 的
     * {@code hardened_clay} 默认怕酸。</p>
     */
    public static boolean isHarmedByAcid(Block block, IBlockState state) {
        Material m = state.getMaterial();

        // liquid：R196 setLiquid() 会 setHarmedByAcid(false)
        if (m == Material.WATER || m == Material.LAVA) {
            return false;
        }
        // 雪 / 传送门 / 透明：R196 显式置 false
        if (m == Material.SNOW || m == Material.CRAFTED_SNOW || m == Material.PORTAL) {
            return false;
        }
        if (m == Material.AIR || m == Material.FIRE || m == Material.BARRIER
                || m == Material.STRUCTURE_VOID) {
            return false;
        }
        // 特判一：1.12.2 把金块也归到 Material.IRON，但 R196 里 iron=setMetal(true) 怕酸、
        // gold=setMetal(false) 抗酸，两者必须分开；anvil 材质在 R196 里默认怕酸（铁砧 → 400）。
        if (m == Material.IRON) {
            return block != Blocks.GOLD_BLOCK;
        }
        if (m == Material.ANVIL) {
            return true;
        }
        // 特判二：硬化黏土在 1.12.2 被归为 ROCK，但 R196 的 hardened_clay 材质默认怕酸。
        if (block == Blocks.HARDENED_CLAY || block == Blocks.STAINED_HARDENED_CLAY) {
            return true;
        }
        // rocky mineral：R196 setRockyMineral() 会 setHarmedByAcid(false)
        if (m == Material.ROCK || m == Material.GLASS || m == Material.REDSTONE_LIGHT
                || m == Material.CORAL || m == Material.DRAGON_EGG) {
            return false;
        }
        return true;
    }

    // ------------------------------------------------------------------
    // getDissolvePeriod
    // ------------------------------------------------------------------

    /** R196 {@code Block.getDissolvePeriod(World,int,int,int,DamageSource)}：忽略 metadata（R196 传 0）。 */
    public static int getDissolvePeriod(World world, BlockPos pos, Type type) {
        return getDissolvePeriod(world.getBlockState(pos), 0, type);
    }

    /**
     * R196 {@code Block.getDissolvePeriod(int metadata, DamageSource)}：{@code Block.java:2390}。
     *
     * <p>逻辑顺序严格照抄，包括「先白名单 → 再材质 → 再看是否实心」这个容易写反的层次。</p>
     */
    public static int getDissolvePeriod(IBlockState state, int metadata, Type type) {
        Block block = state.getBlock();

        if (type == Type.PEPSIN) {
            if (block == Blocks.TRIPWIRE) {
                return GRADUAL;
            }
            if (isHarmedByPepsin(state)) {
                // 布 / 地毯 / 蛋糕：R196 判的是 400 而不是 0
                Material m = state.getMaterial();
                if (m == Material.CLOTH || m == Material.CARPET || m == Material.CAKE) {
                    return GRADUAL;
                }
                return INSTANT;
            }
            return NEVER;
        }

        // ---- 酸液 ----
        if (block instanceof BlockDoor || block instanceof BlockChest
                || block instanceof BlockBasePressurePlate || block instanceof BlockPane) {
            // R196 这里还有 BlockOreStorage（金属存储块），1.12.2 无对应类，改由材质判定覆盖
            return isHarmedByAcid(block, state) ? GRADUAL : NEVER;
        }
        if (block instanceof BlockAnvil) {
            // R196 按砧的金属类型判；1.12.2 铁砧只有铁质（Material.IRON → acid true）→ 400
            return isHarmedByAcid(block, state) ? GRADUAL : NEVER;
        }
        if (block instanceof BlockRailBase || isWoodButton(block, state)
                || block instanceof BlockLever || block instanceof BlockSign
                || block instanceof BlockLadder || block instanceof BlockBed
                || block instanceof BlockPistonBase || block instanceof BlockPistonExtension
                || block instanceof BlockCactus || block instanceof BlockMelon
                || block instanceof BlockPumpkin || block instanceof BlockRedstoneDiode
                || block instanceof BlockTrapDoor || block instanceof BlockEnchantmentTable
                || block instanceof BlockSkull || block instanceof BlockDaylightDetector
                || block instanceof BlockHopper || block == Blocks.HAY_BLOCK) {
            return GRADUAL;
        }
        if (isHarmedByAcid(block, state)) {
            if (isStoneButton(block, state) || block instanceof BlockRedstoneWire) {
                return NEVER;
            }
            if (block instanceof BlockFence || block instanceof BlockFenceGate
                    || block instanceof BlockCauldron || block instanceof BlockCocoa) {
                return GRADUAL;
            }
            if (block instanceof BlockLilyPad || block instanceof BlockLeaves
                    || state.getMaterial() == Material.CLOTH || state.getMaterial() == Material.CAKE) {
                return INSTANT;
            }
            if (!state.isFullCube()) {
                if (block == Blocks.TRIPWIRE_HOOK) {
                    return GRADUAL;
                }
                return INSTANT;
            }
        }
        return NEVER;
    }

    /** R196 {@code BlockButtonWood}：1.12.2 只有一个 {@code BlockButton}，按材质区分。 */
    private static boolean isWoodButton(Block block, IBlockState state) {
        return block instanceof BlockButton && state.getMaterial() == Material.WOOD;
    }

    /** R196 {@code BlockButtonStone}：石质按钮在 R196 里明确不可溶解（→ -1）。 */
    private static boolean isStoneButton(Block block, IBlockState state) {
        return block instanceof BlockButton && state.getMaterial() != Material.WOOD;
    }

    // ------------------------------------------------------------------
    // 接触溶解（Block.onContactWithPepsin / onContactWithAcid）
    // ------------------------------------------------------------------

    /**
     * R196 {@code Block.onContactWithPepsin(World,int,int,int,EnumFace,boolean)}：
     * {@code Block.java:2345-2360}。
     *
     * <p>注意输出语义：命中一个 {@code getDissolvePeriod >= 0} 的方块时，返回「是否被瞬间溶解」
     * （{@code period == 0}）；逐步溶解（400 tick）的方块在这里只播蒸汽特效、不扣进度——
     * 逐 tick 累计溶解由胶质体自己负责（{@code EntityGelatinousCube} 的溶解表）。</p>
     *
     * @param showParticleFxForGradual R196 的 {@code show_particle_fx_for_gradual}：
     *                                 投掷物接触传 true（每 tick 接触都冒蒸汽）
     */
    public static boolean onContactWithPepsin(World world, BlockPos pos, EnumFacing face,
                                              boolean showParticleFxForGradual) {
        boolean onServer = !world.isRemote;
        int period = getDissolvePeriod(world, pos, Type.PEPSIN);
        if (period >= 0) {
            if (onServer) {
                if (period == 0 || showParticleFxForGradual) {
                    spawnSteamParticlesBroadcast(world, pos, false);
                }
                if (period == 0) {
                    return world.setBlockToAir(pos);
                }
            }
            return period == 0;
        }
        return false;
    }

    /**
     * R196 {@code Block.onContactWithAcid(World,int,int,int,EnumFace,boolean)}：
     * {@code Block.java:2362-2388}。
     *
     * <p>草方块 / 菌丝在「命中面为空或为顶面」时变成泥土（R196 直接 {@code setBlock(dirt)}，
     * metadata 归 0）并播 {@code smoke_and_steam}；其余走 {@code getDissolvePeriod(acid)}。
     * 瞬间溶解播 {@code smoke_and_steam}、逐步溶解播 {@code steam}。</p>
     */
    public static boolean onContactWithAcid(World world, BlockPos pos, EnumFacing face,
                                            boolean showParticleFxForGradual) {
        boolean onServer = !world.isRemote;
        Block block = world.getBlockState(pos).getBlock();
        if (block == Blocks.GRASS || block == Blocks.MYCELIUM) {
            if (face == null || face == EnumFacing.UP) {
                if (onServer) {
                    world.setBlockState(pos, Blocks.DIRT.getDefaultState());
                    spawnSteamParticlesBroadcast(world, pos, true);
                }
                return true;
            }
        } else {
            int period = getDissolvePeriod(world, pos, Type.ACID);
            if (period >= 0) {
                if (onServer) {
                    if (period == 0 || showParticleFxForGradual) {
                        spawnSteamParticlesBroadcast(world, pos, period == 0);
                    }
                    if (period == 0) {
                        return world.setBlockToAir(pos);
                    }
                }
                return period == 0;
            }
        }
        return false;
    }

    /**
     * 接触溶解的粒子广播版：服务端走 {@code WorldServer.spawnParticle}（附近玩家可见），
     * 客户端走本地 {@code World.spawnParticle}。视觉映射同 {@link #spawnSteamParticles}。
     */
    private static void spawnSteamParticlesBroadcast(World world, BlockPos pos, boolean acidic) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        if (world instanceof net.minecraft.world.WorldServer) {
            net.minecraft.world.WorldServer ws = (net.minecraft.world.WorldServer) world;
            ws.spawnParticle(EnumParticleTypes.CLOUD, x, y, z, 3, 0.15D, 0.15D, 0.15D, 0.01D);
            if (acidic) {
                ws.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z, 3, 0.15D, 0.15D, 0.15D, 0.01D);
            }
        } else if (world.isRemote) {
            for (int i = 0; i < 3; ++i) {
                world.spawnParticle(EnumParticleTypes.CLOUD, x, y, z,
                        (world.rand.nextDouble() - 0.5D) * 0.3D,
                        world.rand.nextDouble() * 0.2D,
                        (world.rand.nextDouble() - 0.5D) * 0.3D);
            }
            if (acidic) {
                for (int i = 0; i < 3; ++i) {
                    world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z,
                            (world.rand.nextDouble() - 0.5D) * 0.3D,
                            world.rand.nextDouble() * 0.2D,
                            (world.rand.nextDouble() - 0.5D) * 0.3D);
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // 销毁（不掉落）
    // ------------------------------------------------------------------

    /**
     * R196 {@code World.destroyBlockWithoutDroppingItem(x,y,z,EnumBlockFX)}：{@code World.java:1130}。
     *
     * <p>1.12.2 用 {@code setBlockToAir} 表达「不掉落即销毁」；双格方块（门/床）连带另一半，
     * 与 R196 里对 {@code IBlockWithPartner} 的处理等价。</p>
     *
     * @param acidic true 用「烟 + 蒸汽」，false 只用蒸汽——对应 R196
     *               {@code isAcidic() ? EnumBlockFX.smoke_and_steam : EnumBlockFX.steam}
     */
    public static boolean destroyBlockWithoutDroppingItem(World world, BlockPos pos, boolean acidic) {
        IBlockState state = world.getBlockState(pos);
        if (state.getMaterial() == Material.AIR) {
            return false;
        }
        Block block = state.getBlock();

        // 门是竖直双格（R196 的 IBlockWithPartner）；床的 partner 在水平 facing 方向，
        // 1.12.2 清掉一半后 BlockBed 自己会带走另一半，无需特殊处理。
        if (block instanceof BlockDoor) {
            BlockDoor.EnumDoorHalf half = state.getValue(BlockDoor.HALF);
            BlockPos other = half == BlockDoor.EnumDoorHalf.UPPER ? pos.down() : pos.up();
            if (world.getBlockState(other).getBlock() == block) {
                spawnSteamParticles(world, other, false);
                world.setBlockToAir(other);
            }
        }

        spawnSteamParticles(world, pos, acidic);
        world.setBlockToAir(pos);
        return true;
    }

    /**
     * R196 {@code EnumBlockFX.steam} / {@code smoke_and_steam} / {@code steam_particles_only}
     * 的 1.12.2 近似（MITE 运行时通过 {@code Packet85SimpleSignal} 让客户端播自定义粒子，
     * 1.12.2 没有对应枚举，用原版 {@code CLOUD}/{@code SMOKE_NORMAL} 表达视觉效果）。
     */
    public static void spawnSteamParticles(World world, BlockPos pos, boolean acidic) {
        double x = pos.getX() + 0.5D;
        double y = pos.getY() + 0.5D;
        double z = pos.getZ() + 0.5D;
        for (int i = 0; i < 3; ++i) {
            world.spawnParticle(EnumParticleTypes.CLOUD, x, y, z,
                    (world.rand.nextDouble() - 0.5D) * 0.3D,
                    world.rand.nextDouble() * 0.2D,
                    (world.rand.nextDouble() - 0.5D) * 0.3D);
        }
        if (acidic) {
            for (int i = 0; i < 3; ++i) {
                world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL, x, y, z,
                        (world.rand.nextDouble() - 0.5D) * 0.3D,
                        world.rand.nextDouble() * 0.2D,
                        (world.rand.nextDouble() - 0.5D) * 0.3D);
            }
        }
    }
}
