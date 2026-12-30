package name.icpm.feature.watcher;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.BlockPane;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import name.icpm.feature.mining.ICPMMiningLevels;
import name.icpm.feature.mob.elemental.EntityEarthElemental;
import name.icpm.feature.moon.ICPMMoonPhase;

/**
 * R196 {@code EntityAnimalWatcher.java} 的 1.12.2 承载：埋在墙体/围栏后追踪并挖穿方块的怪物行为。
 *
 * <p>R196 中 {@code EntityEarthElemental / EntityGhoul / EntityZombie} 都继承
 * {@code EntityAnimalWatcher}；1.12.2 不改这三者的继承链，统一把状态挂在
 * {@code Entity.getEntityData()} 的 {@code ICPM_Watcher} 子 tag，由
 * {@link ICPMAIWatchAnimal} 与 {@link ICPMWatcherEvents} 驱动。
 *
 * <p>逐条对照 R196 的判定与数值：
 * <ul>
 *   <li>{@code :54-61} 手持剑/棍/镰刀禁止挖掘（1.12.2 无 cudgel/scythe 类，按注册名后缀判定）；</li>
 *   <li>{@code :63-66} 会掉落的方块：沙/砾石等 {@code BlockFalling}、仙人掌、火把、雪层；</li>
 *   <li>{@code :68-132} 每 10 点 {@code destroy_block_progress} 破坏一格，玻璃播 2001 音效，
 *       普通块播 {@code dig} 音效，破坏后调整挖掘高度并处理上方易落方块；</li>
 *   <li>{@code :169-209} 挖掘距离平方 ≤ 3.25、仅可挖脚高至脚高+1（持铲可向下）、液体禁挖、
 *       非需工具块与工具有效块白名单、禁止重复宣称同一格；</li>
 *   <li>{@code :239-261} 冷却 = {@code (int)(300 * hardness)}，狂暴 /2，
 *       土元素按普通/硬化/其它黏土 /4 /6 /8，工具再除以 {@code 1 + strVsBlock * 0.5}；</li>
 *   <li>{@code :263-277,279-309} 每 tick 朝向目标格、失格取消、NBT 持久化、死亡取消。</li>
 * </ul>
 *
 * <p><b>平台口径（非跳过）</b>：R196 的 {@code world.watchAnimal(...)} 是 1.6.4 的挖掘进度包，
 * 1.12.2 无对应协议；进度以 {@code ICPM_Watcher} NBT 子 tag 保存与同步。
 * {@code getBlockCollisionForPhysicalReach} 的射线判定以 1.12.2 {@code World.rayTraceBlocks}
 * 实现，视线遮挡与物理可达的细分策略按 1.12.2 可用接口近似。</p>
 */
public final class ICPMAnimalWatcher {

    private static final String TAG = "ICPM_Watcher";
    private static final String K_ACTIVE = "is_destroying_block";
    private static final String K_X = "destroy_block_x";
    private static final String K_Y = "destroy_block_y";
    private static final String K_Z = "destroy_block_z";
    private static final String K_PROGRESS = "destroy_block_progress";
    private static final String K_COOLOFF = "destroy_block_cooloff";
    private static final String K_PAUSE = "destroy_pause_ticks";

    private ICPMAnimalWatcher() {
    }

    private static NBTTagCompound tag(EntityMob mob) {
        NBTTagCompound root = mob.getEntityData();
        if (!root.hasKey(TAG, 10)) {
            root.setTag(TAG, new NBTTagCompound());
        }
        return root.getCompoundTag(TAG);
    }

    public static boolean isDestroyingBlock(EntityMob mob) {
        return tag(mob).getBoolean(K_ACTIVE);
    }

    public static BlockPos getDestroyBlockPos(EntityMob mob) {
        NBTTagCompound t = tag(mob);
        return new BlockPos(t.getInteger(K_X), t.getInteger(K_Y), t.getInteger(K_Z));
    }

    public static int getDestroyBlockProgress(EntityMob mob) {
        return tag(mob).getInteger(K_PROGRESS);
    }

    public static int getDestroyPauseTicks(EntityMob mob) {
        return tag(mob).getInteger(K_PAUSE);
    }

    public static void setDestroyPauseTicks(EntityMob mob, int ticks) {
        tag(mob).setInteger(K_PAUSE, ticks);
    }

    /** R196 {@code EntityAnimalWatcher.java:54-57}。 */
    public static boolean isHoldingItemThatPreventsDigging(EntityLivingBase mob) {
        ItemStack held = mob.getHeldItemMainhand();
        if (held.isEmpty()) {
            return false;
        }
        Item item = held.getItem();
        if (item instanceof ItemSword) {
            return true;
        }
        String path = item.getRegistryName() == null ? "" : item.getRegistryName().getPath();
        return path.endsWith("_cudgel") || path.endsWith("_scythe");
    }

    /** R196 {@code EntityAnimalWatcher.java:59-61}。 */
    public static boolean isDiggingEnabled(EntityLivingBase mob) {
        return !isHoldingItemThatPreventsDigging(mob);
    }

    /** R196 {@code EntityAnimalWatcher.java:63-66}。 */
    public static boolean blockWillFall(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        return block instanceof BlockFalling
                || block == Blocks.CACTUS
                || block == Blocks.TORCH
                || block == Blocks.REDSTONE_TORCH
                || block == Blocks.SNOW_LAYER;
    }

    /** R196 {@code EntityAnimalWatcher.java:134-150}。 */
    public static double getCenterPosYForBlockDestroying(EntityMob mob) {
        return mob.posY + (double) (mob.height * 0.5F);
    }

    public static Vec3d getEyePosForBlockDestroying(EntityMob mob) {
        return mob.getPositionEyes(1.0F);
    }

    public static Vec3d getAttackerLegPosForBlockDestroying(EntityMob mob) {
        return new Vec3d(mob.posX, mob.posY + (double) (mob.height * 0.25F), mob.posZ);
    }

    public static Vec3d getTargetEntityCenterPosForBlockDestroying(EntityLivingBase target) {
        return new Vec3d(target.posX, target.posY + (double) (target.height / 2.0F), target.posZ);
    }

    private static boolean hasDownwardsDiggingTool(EntityLivingBase mob) {
        ItemStack held = mob.getHeldItemMainhand();
        return !held.isEmpty() && held.getItem() instanceof ItemSpade;
    }

    /** R196 {@code EntityAnimalWatcher.java:157-167}：4×4×4 内是否有别的观察者正在挖同一格。 */
    private static boolean isBlockClaimedByAnother(EntityMob mob, BlockPos pos) {
        AxisAlignedBB bb = new AxisAlignedBB(
                mob.posX - 4.0D, mob.posY - 4.0D, mob.posZ - 4.0D,
                mob.posX + 4.0D, mob.posY + 4.0D, mob.posZ + 4.0D);
        List<Entity> entities = mob.world.getEntitiesWithinAABBExcludingEntity(mob, bb);
        for (Entity entity : entities) {
            if (!(entity instanceof EntityMob)) {
                continue;
            }
            NBTTagCompound t = ((EntityMob) entity).getEntityData().getCompoundTag(TAG);
            if (t.getBoolean(K_ACTIVE)
                    && t.getInteger(K_X) == pos.getX()
                    && t.getInteger(K_Y) == pos.getY()
                    && t.getInteger(K_Z) == pos.getZ()) {
                return true;
            }
        }
        return false;
    }

    /** 从起点到目标格中心的射线是否畅通（允许命中目标格本身）。 */
    private static boolean hasClearReach(World world, Vec3d from, BlockPos target) {
        Vec3d to = new Vec3d(target.getX() + 0.5D, target.getY() + 0.5D, target.getZ() + 0.5D);
        RayTraceResult hit = world.rayTraceBlocks(from, to, false, true, false);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            return true;
        }
        return hit.getBlockPos().equals(target);
    }

    private static boolean isFrenzied(EntityMob mob) {
        return ICPMMoonPhase.isBloodMoon(mob.world);
    }

    /** R196 {@code EntityAnimalWatcher.java:169-209}。 */
    public static boolean canDestroyBlock(EntityMob mob, BlockPos pos, boolean checkClipping) {
        if (isHoldingItemThatPreventsDigging(mob)) {
            return false;
        }
        int footY = floorDouble(mob.posY + 0.001D);
        if (pos.getY() < footY && !hasDownwardsDiggingTool(mob)) {
            return false;
        }
        if (pos.getY() > footY + 1) {
            return false;
        }
        World world = mob.world;
        double dx = mob.posX - (pos.getX() + 0.5D);
        double dy = getCenterPosYForBlockDestroying(mob) - (pos.getY() + 0.5D);
        double dz = mob.posZ - (pos.getZ() + 0.5D);
        if (dx * dx + dy * dy + dz * dz > 3.25D) {
            return false;
        }
        if (checkClipping) {
            Vec3d eye = getEyePosForBlockDestroying(mob);
            Vec3d leg = getAttackerLegPosForBlockDestroying(mob);
            if (!hasClearReach(world, eye, pos) && !hasClearReach(world, leg, pos)) {
                return false;
            }
        }
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        if (block == Blocks.AIR || state.getMaterial().isLiquid()) {
            return false;
        }
        if (mob instanceof EntityEarthElemental) {
            // R196 EntityEarthElemental.java:91：getBlock().getMinHarvestLevel(0)
            int earthLevel = ICPMMiningLevels.getMiteBlockHarvestLevel(((EntityEarthElemental) mob).getBlock());
            if (ICPMMiningLevels.getMiteBlockHarvestLevel(block) <= earthLevel) {
                return !isBlockClaimedByAnother(mob, pos);
            }
        }
        ItemStack held = mob.getHeldItemMainhand();
        boolean hasEffectiveTool = !held.isEmpty()
                && held.getItem() instanceof ItemTool
                && held.getItem().getDestroySpeed(held, state) > 0.0F;
        boolean allowed = ICPMMiningLevels.getMiteBlockHarvestLevel(block) == 0
                || (isFrenzied(mob) && ICPMMiningLevels.getMiteBlockHarvestLevel(block) < 2)
                || hasEffectiveTool
                || block == Blocks.SAND || block == Blocks.DIRT || block == Blocks.GRASS
                || block == Blocks.GRAVEL || block == Blocks.SNOW_LAYER
                || block == Blocks.FARMLAND || block == Blocks.CLAY
                || block == Blocks.LEAVES || block == Blocks.LEAVES2
                || block == Blocks.WOOL || block == Blocks.CACTUS
                    && (mob.isEntityUndead() || mob.isImmuneToFire())
                || block == Blocks.SPONGE || block == Blocks.PUMPKIN || block == Blocks.MELON_BLOCK
                || block == Blocks.MYCELIUM || block == Blocks.HAY_BLOCK
                || (block instanceof BlockPane && state.getMaterial() == Material.GLASS);
        return allowed && !isBlockClaimedByAnother(mob, pos);
    }

    /** R196 {@code EntityAnimalWatcher.java:211-227}。 */
    public static boolean setBlockToDig(EntityMob mob, BlockPos pos, boolean checkClipping) {
        if (!canDestroyBlock(mob, pos, checkClipping)) {
            return false;
        }
        NBTTagCompound t = tag(mob);
        t.setBoolean(K_ACTIVE, true);
        if (t.getInteger(K_X) == pos.getX()
                && t.getInteger(K_Y) == pos.getY()
                && t.getInteger(K_Z) == pos.getZ()) {
            return true;
        }
        int y = pos.getY();
        int footY = floorDouble(mob.posY + 0.001D);
        if (y == footY + 1 && mob.world.getBlockState(pos).getBlock() == Blocks.CACTUS
                && canDestroyBlock(mob, new BlockPos(pos.getX(), y - 1, pos.getZ()), checkClipping)) {
            y--;
        }
        t.setInteger(K_PROGRESS, -1);
        t.setInteger(K_X, pos.getX());
        t.setInteger(K_Y, y);
        t.setInteger(K_Z, pos.getZ());
        if (!t.hasKey(K_COOLOFF)) {
            t.setInteger(K_COOLOFF, 40);
        }
        return true;
    }

    /** R196 {@code EntityAnimalWatcher.java:229-237}。 */
    public static void cancelBlockDestruction(EntityMob mob) {
        NBTTagCompound t = tag(mob);
        if (!t.getBoolean(K_ACTIVE)) {
            return;
        }
        t.setBoolean(K_ACTIVE, false);
        t.setInteger(K_PROGRESS, -1);
        t.setInteger(K_COOLOFF, 40);
    }

    /** R196 {@code EntityAnimalWatcher.java:239-261}。 */
    public static int getCooloffForBlock(EntityMob mob) {
        NBTTagCompound t = tag(mob);
        BlockPos pos = getDestroyBlockPos(mob);
        IBlockState state = mob.world.getBlockState(pos);
        if (state.getBlock() == Blocks.AIR) {
            return 40;
        }
        int cooloff = (int) (300.0F * state.getBlockHardness(mob.world, pos));
        if (isFrenzied(mob)) {
            cooloff /= 2;
        }
        if (mob instanceof EntityEarthElemental) {
            EntityEarthElemental elemental = (EntityEarthElemental) mob;
            cooloff = elemental.isNormalClay() ? (cooloff / 4)
                    : (elemental.isHardenedClay() ? (cooloff / 6) : (cooloff / 8));
        }
        ItemStack held = mob.getHeldItemMainhand();
        if (!held.isEmpty() && held.getItem() instanceof ItemTool) {
            cooloff = (int) ((float) cooloff
                    / (1.0F + held.getItem().getDestroySpeed(held, state) * 0.5F));
        }
        return cooloff;
    }

    /** R196 {@code EntityAnimalWatcher.java:68-132}。 */
    public static void partiallyDestroyBlock(EntityMob mob) {
        NBTTagCompound t = tag(mob);
        BlockPos pos = getDestroyBlockPos(mob);
        if (!canDestroyBlock(mob, pos, true)) {
            cancelBlockDestruction(mob);
            return;
        }
        World world = mob.world;
        IBlockState state = world.getBlockState(pos);
        Block block = state.getBlock();
        int footY = floorDouble(mob.posY + 0.001D);
        if (block == Blocks.CACTUS && !isHoldingItemThatPreventsDigging(mob)) {
            mob.attackEntityFrom(DamageSource.CACTUS, 1.0F);
        }
        int progress = t.getInteger(K_PROGRESS) + 1;
        if (progress < 10) {
            t.setInteger(K_PROGRESS, progress);
            t.setBoolean(K_ACTIVE, true);
        } else {
            t.setInteger(K_PROGRESS, -1);
            if (state.getMaterial() == Material.GLASS) {
                world.playEvent(2001, pos, Block.getStateId(state));
            }
            java.util.List<ItemStack> drops = block.getDrops(world, pos, state, 0);
            for (ItemStack drop : drops) {
                Block.spawnAsEntity(world, pos, drop);
            }
            world.setBlockToAir(pos);
            if (blockWillFall(world, pos.up())) {
                // R196 :94-103：3×1×3 内同类近战 AI 的 attackTick 至少暂停 10 tick
                AxisAlignedBB bb = mob.getEntityBoundingBox().expand(3.0D, 1.0D, 3.0D);
                List<EntityLivingBase> nearby = world.getEntitiesWithinAABB(EntityLivingBase.class, bb);
                for (EntityLivingBase living : nearby) {
                    if (!(living instanceof net.minecraft.entity.EntityLiving)) {
                        continue;
                    }
                    for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry
                            : ((net.minecraft.entity.EntityLiving) living).tasks.taskEntries) {
                        if (entry.action instanceof net.minecraft.entity.ai.EntityAIAttackMelee) {
                            int tick = net.minecraftforge.fml.common.ObfuscationReflectionHelper
                                    .getPrivateValue(net.minecraft.entity.ai.EntityAIAttackMelee.class,
                                            (net.minecraft.entity.ai.EntityAIAttackMelee) entry.action,
                                            "attackTick", "field_75439_d");
                            if (tick < 10) {
                                net.minecraftforge.fml.common.ObfuscationReflectionHelper.setPrivateValue(
                                        net.minecraft.entity.ai.EntityAIAttackMelee.class,
                                        (net.minecraft.entity.ai.EntityAIAttackMelee) entry.action,
                                        10, "attackTick", "field_75439_d");
                            }
                        }
                    }
                }
            }
            ItemStack held = mob.getHeldItemMainhand();
            if (!held.isEmpty()) {
                held.getItem().onBlockDestroyed(held, world, state, pos, mob);
            }
            t.setBoolean(K_ACTIVE, false);
            IBlockState above = world.getBlockState(pos.up());
            if (above.getBlock() instanceof BlockFalling) {
                t.setBoolean(K_ACTIVE, true);
                t.setInteger(K_PAUSE, 10);
            } else if (above.getBlock() != Blocks.AIR && !blockWillFall(world, pos.up())) {
                int nextY = (pos.getY() == footY
                        && canDestroyBlock(mob, new BlockPos(pos.getX(), pos.getY() + 1, pos.getZ()), true))
                        ? pos.getY() + 1 : pos.getY() - 1;
                t.setInteger(K_Y, nextY);
                t.setBoolean(K_ACTIVE, true);
                t.setInteger(K_PAUSE, 10);
            } else if (pos.getY() == footY + 1
                    && !isAirOrPassable(world, new BlockPos((int) mob.posX, (int) mob.posY + 2, (int) mob.posZ))
                    && canDestroyBlock(mob, pos.down(), true)) {
                t.setBoolean(K_ACTIVE, true);
                t.setInteger(K_PAUSE, 10);
                t.setInteger(K_Y, pos.getY() - 1);
            }
            if (above.getBlock() instanceof BlockFalling) {
                // 1.12.2 的 BlockFalling 由邻块更新触发下落（等价 R196 BlockUnderminable.tryToFall）
                world.scheduleUpdate(pos.up(), above.getBlock(), 1);
            }
        }
        // R196 :126-131：玻璃放地方音，其余播挖掘音效
        if (state.getMaterial() == Material.GLASS) {
            world.playSound(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                    net.minecraft.init.SoundEvents.BLOCK_GLASS_BREAK,
                    net.minecraft.util.SoundCategory.BLOCKS, 3.0F, 1.0F);
        } else {
            world.playEvent(2001, pos, Block.getStateId(state));
        }
    }

    static boolean isAirOrPassable(World world, BlockPos pos) {
        IBlockState state = world.getBlockState(pos);
        return state.getBlock() == Blocks.AIR
                || state.getMaterial() == Material.PLANTS
                || state.getMaterial() == Material.VINE;
    }

    /** R196 {@code EntityAnimalWatcher.java:263-277}。 */
    public static void onUpdate(EntityMob mob) {
        NBTTagCompound t = tag(mob);
        if (t.getBoolean(K_ACTIVE)) {
            if (t.getInteger(K_PAUSE) <= 0) {
                BlockPos pos = getDestroyBlockPos(mob);
                mob.getLookHelper().setLookPosition(
                        pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D, 10.0F, mob.getVerticalFaceSpeed());
                if (!canDestroyBlock(mob, pos, true)) {
                    cancelBlockDestruction(mob);
                }
            }
        } else {
            t.setInteger(K_COOLOFF, 40);
            t.setInteger(K_PROGRESS, -1);
        }
    }

    private static int floorDouble(double value) {
        return (int) Math.floor(value);
    }
}
