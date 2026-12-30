package name.icpm.entity.ai;

import name.icpm.common.ICPMMoonPhase;
import name.icpm.common.MobGoalSelectorAccess;
import name.icpm.entity.monster.EarthElementalEntity;
import name.icpm.entity.monster.EarthElementalType;
import name.icpm.item.ICPMToolProperties;
import name.icpm.mixin.MeleeAttackGoalAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * R196「挖掘型怪物」挖掘状态机 —— {@code EntityAnimalWatcher} 的逐字段/逐公式忠实移植。
 *
 * <p>R196 原文（src_deobf/.../EntityAnimalWatcher.java + EntityAIWatchAnimal.java）：
 * <ul>
 *   <li>字段：{@code is_destroying_block / destroy_block_x|y|z / destroy_block_progress /
 *       destroy_block_cooloff(初值 40) / destroy_pause_ticks}；</li>
 *   <li>{@code isHoldingItemThatPreventsDigging()}：手持<b>剑 / 短棒(Cudgel) / 镰刀(Scythe)</b> → 禁止挖掘；</li>
 *   <li>{@code canDestroyBlock}：材料不要求工具，或（frenzied 且 minHarvestLevel&lt;2），或持有对该方块
 *       {@code getStrVsBlock > 0} 的有效工具，或属于硬编码白名单（沙/土/草/沙砾/雪块/耕地/黏土/树叶/
 *       羊毛/海绵/南瓜/西瓜/菌丝/干草/玻璃板/仙人掌(不死)）→ 可挖；液体与 null 一律不可挖；</li>
 *   <li>{@code getCooloffForBlock()}：{@code cooloff = 300 × hardness}（frenzied 再 /2），手持 ItemTool 时
 *       {@code cooloff /= (1 + strVsBlock × 0.5)}；无方块时回落 40；</li>
 *   <li>调度（{@code EntityAIWatchAnimal.updateTask}）：暂停中递减直接返回 → {@code cooloff == 10} 时挥手臂 →
 *       递减 {@code cooloff}，未到 0 返回 → 否则 {@code cooloff = getCooloffForBlock()} 并
 *       {@code partiallyDestroyBlock()}；</li>
 *   <li>{@code partiallyDestroyBlock()}：{@code ++progress}，{@code progress < 10} 只更新裂纹；
 *       {@code >= 10} 时掉落 + 置空 + 播放 2001 音效 + 重置进度，并按上方/下方方块决定是否带 10 tick
 *       暂停继续挖。</li>
 * </ul>
 *
 * <p>1.21.11 的等价映射：R196 {@code Material.requiresTool} → {@code state.requiresCorrectToolForDrops()}；
 * R196 {@code getStrVsBlock} → {@code stack.getDestroySpeed(state)}（均为"该工具对该方块的速度"）；
 * R196 的 {@code minHarvestLevel} 比较 → {@code stack.isCorrectToolForDrops(state)}。
 */
public final class R196BlockDigger {

    /** R196 destroy_block_cooloff 初值。 */
    public static final int DEFAULT_COOLOFF = 40;
    /** R196 进度达到 10 即破坏方块（destroy_block_progress）。 */
    public static final int PROGRESS_TO_BREAK = 10;
    /** R196 EntityAnimalWatcher.java:279-309 的 NBT 子标签名。 */
    private static final String TAG_WATCHER = "ICPM_Watcher";

    /** R196 EntityAnimalWatcher.java:83 距离平方上限 3.25。 */
    private static final double MAX_REACH_SQ = 3.25;

    /** 同世界内正在挖掘的实体状态表，用于 R196 isBlockClaimedByAnother。 */
    public static final Map<UUID, R196BlockDigger> BY_UUID = new ConcurrentHashMap<>();

    private final Mob mob;

    private boolean destroying;
    private BlockPos pos;
    private int progress = -1;
    private int cooloff = DEFAULT_COOLOFF;
    private int pauseTicks;

    public R196BlockDigger(Mob mob) {
        this.mob = mob;
        BY_UUID.put(mob.getUUID(), this);
    }

    /** R196 EntityAnimalWatcher.java:279-309 的 NBT 持久化。 */
    public void save(ValueOutput out) {
        if (!destroying) {
            return;
        }
        ValueOutput t = out.child(TAG_WATCHER);
        t.putBoolean("is_destroying_block", true);
        if (pos != null) {
            t.putInt("destroy_block_x", pos.getX());
            t.putInt("destroy_block_y", pos.getY());
            t.putInt("destroy_block_z", pos.getZ());
        }
        t.putInt("destroy_block_progress", progress);
        t.putInt("destroy_block_cooloff", cooloff);
        t.putInt("destroy_pause_ticks", pauseTicks);
    }

    public void load(ValueInput in) {
        Optional<ValueInput> child = in.child(TAG_WATCHER);
        if (child.isEmpty()) {
            return;
        }
        ValueInput t = child.get();
        if (!t.getBooleanOr("is_destroying_block", false)) {
            return;
        }
        destroying = true;
        pos = new BlockPos(
                t.getIntOr("destroy_block_x", 0),
                t.getIntOr("destroy_block_y", 0),
                t.getIntOr("destroy_block_z", 0));
        progress = t.getIntOr("destroy_block_progress", -1);
        cooloff = t.getIntOr("destroy_block_cooloff", DEFAULT_COOLOFF);
        pauseTicks = t.getIntOr("destroy_pause_ticks", 0);
    }

    public boolean isDestroying() {
        return destroying;
    }

    public BlockPos pos() {
        return pos;
    }

    // ==================== R196 判定 ====================

    /** R196 EntityAnimalWatcher.isHoldingItemThatPreventsDigging：剑 / 短棒 / 镰刀 禁止挖掘。 */
    public boolean isHoldingItemThatPreventsDigging() {
        ItemStack held = mob.getMainHandItem();
        if (held.isEmpty()) {
            return false;
        }
        // 1.21.11 无 SwordItem 类 → 用 #minecraft:swords 物品标签判定剑
        if (held.is(ItemTags.SWORDS)) {
            return true;
        }
        ICPMToolProperties.ToolCategory cat = ICPMToolProperties.INSTANCE.getToolCategory(held);
        return cat == ICPMToolProperties.ToolCategory.CUDGEL
                || cat == ICPMToolProperties.ToolCategory.SCYTHE;
    }

    /**
     * R196 {@code EntityZombie.isDiggingEnabled:412-420}：
     * 非"禁挖物品" 且（聪明 ‖ 狂热 ‖ 手持工具）。丧尸/矿工僵尸共用此语义。
     * （基类 {@code EntityAnimalWatcher.isDiggingEnabled} 仅要求非禁挖物品；此处用僵尸的更严格版本。）
     */
    public boolean isDiggingEnabled() {
        if (isHoldingItemThatPreventsDigging()) {
            return false;
        }
        if (mob instanceof Zombie zombie && ZombieMiteState.get(zombie).smart) {
            return true;
        }
        // R196: getHeldItem() instanceof ItemTool → 用 ICPM 工具分类等价判定
        return ICPMToolProperties.INSTANCE.getToolCategory(mob.getMainHandItem()) != null;
    }

    /** 是否持有对该方块"有效"的工具（R196 has_effective_tool：ItemTool 且 getStrVsBlock > 0）。 */
    public boolean hasEffectiveTool(BlockState state) {
        ItemStack held = mob.getMainHandItem();
        if (held.isEmpty() || ICPMToolProperties.INSTANCE.getToolCategory(held) == null) {
            return false;
        }
        return held.getDestroySpeed(state) > 1.0f;
    }

    /** R196 硬编码白名单：即使材料 requiresTool 也照挖的方块。 */
    private static boolean isWhitelisted(BlockState state) {
        return state.is(Blocks.SAND) || state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK)
                || state.is(Blocks.GRAVEL) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.FARMLAND)
                || state.is(Blocks.CLAY) || state.is(net.minecraft.tags.BlockTags.LEAVES)
                || state.is(net.minecraft.tags.BlockTags.WOOL)
                || state.is(Blocks.SPONGE) || state.is(Blocks.PUMPKIN) || state.is(Blocks.MELON)
                || state.is(Blocks.MYCELIUM) || state.is(Blocks.HAY_BLOCK) || state.is(Blocks.GLASS_PANE)
                || state.is(Blocks.CACTUS) || state.is(Blocks.CARVED_PUMPKIN) || state.is(Blocks.JACK_O_LANTERN)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL) || state.is(Blocks.SOUL_SAND)
                || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.MOSS_BLOCK) || state.is(Blocks.COCOA);
    }

    /** R196 EntityAnimalWatcher.java:153-155：4×4×4 内是否已有别的挖掘者宣称同一格。 */
    private boolean isBlockClaimedByAnother(BlockPos p) {
        AABB bb = new AABB(
                mob.getX() - 4.0, mob.getY() - 4.0, mob.getZ() - 4.0,
                mob.getX() + 4.0, mob.getY() + 4.0, mob.getZ() + 4.0);
        for (Entity e : mob.level().getEntities(mob, bb)) {
            if (!(e instanceof Mob other) || e == mob) {
                continue;
            }
            R196BlockDigger otherDigger = BY_UUID.get(e.getUUID());
            if (otherDigger != null && otherDigger.destroying && p.equals(otherDigger.pos)) {
                return true;
            }
        }
        return false;
    }

    /** R196 EntityAnimalWatcher.java:142：持铲才能向下挖。 */
    private boolean hasDownwardsDiggingTool() {
        ItemStack held = mob.getMainHandItem();
        return !held.isEmpty() && ICPMToolProperties.INSTANCE.getToolCategory(held) == ICPMToolProperties.ToolCategory.SHOVEL;
    }

    /** R196 EntityAnimalWatcher.java:169-209 的完整判定。 */
    public boolean canDestroyBlock(BlockPos p) {
        if (p == null || !(mob.level() instanceof ServerLevel level)) {
            return false;
        }
        if (isHoldingItemThatPreventsDigging()) {
            return false;
        }
        BlockState state = level.getBlockState(p);
        int footY = mob.blockPosition().getY();
        if (p.getY() < footY && !hasDownwardsDiggingTool()) {
            return false;
        }
        if (p.getY() > footY + 1) {
            return false;
        }
        double dx = mob.getX() - (p.getX() + 0.5);
        double dy = (mob.getY() + mob.getBbHeight() * 0.5) - (p.getY() + 0.5);
        double dz = mob.getZ() - (p.getZ() + 0.5);
        if (dx * dx + dy * dy + dz * dz > MAX_REACH_SQ) {
            return false;
        }
        // R196: 土元素按自身可采掘等级放行（EntityAnimalWatcher.java:189-194）
        if (mob instanceof EarthElementalEntity elemental) {
            EarthElementalType type = elemental.getElementType();
            // 1.21.11 无 R196 getBlockHarvestLevel：以工具标签近似土元素采掘能力
            boolean earthCanDig = type != EarthElementalType.PLANK || !stateNeedsIronOrBetter(state);
            if (earthCanDig && !state.isAir() && !state.liquid()
                    && state.getDestroySpeed(level, p) >= 0.0f) {
                return !isBlockClaimedByAnother(p);
            }
        }
        if (state.isAir() || state.liquid()) {
            return false;
        }
        float hardness = state.getDestroySpeed(level, p);
        if (hardness < 0.0f) {
            return false; // 基岩/屏障等：R196 由 getBlockHardness < 0 排除
        }
        boolean frenzied = ICPMMoonPhase.isBloodMoonDay(level);
        // R196: !requiresTool || (frenzied && minHarvestLevel < 2) || has_effective_tool || 白名单
        if (!state.requiresCorrectToolForDrops()
                || (frenzied && !stateNeedsIronOrBetter(state))
                || hasEffectiveTool(state)
                || isWhitelisted(state)) {
            return !isBlockClaimedByAnother(p);
        }
        return false;
    }

    /** R196 minHarvestLevel >= 2 的 1.21.11 近似：需铁/钻石工具的方块。 */
    private static boolean stateNeedsIronOrBetter(BlockState state) {
        return state.is(BlockTags.NEEDS_IRON_TOOL) || state.is(BlockTags.NEEDS_DIAMOND_TOOL);
    }

    // ==================== R196 调度 ====================

    /** R196 EntityAnimalWatcher.java:211-227 setBlockToDig。 */
    public boolean setBlockToDig(BlockPos p) {
        if (!canDestroyBlock(p)) {
            return false;
        }
        this.destroying = true;
        if (p.equals(this.pos)) {
            return true;
        }
        int y = p.getY();
        int footY = mob.blockPosition().getY();
        // R196 :217-220：脚高+1 的仙人掌改为挖其下方一格
        if (y == footY + 1 && mob.level().getBlockState(p).is(Blocks.CACTUS)
                && canDestroyBlock(p.below())) {
            p = p.below();
        }
        this.progress = -1;
        this.pos = p;
        return true;
    }

    /** R196 EntityAnimalWatcher.java:229-237 cancelBlockDestruction：清除裂纹、复位冷却。 */
    public void cancelBlockDestruction() {
        if (!destroying) {
            return;
        }
        if (pos != null && mob.level() instanceof ServerLevel level) {
            level.destroyBlockProgress(mob.getId(), pos, -1);
        }
        this.destroying = false;
        this.progress = -1;
        this.cooloff = DEFAULT_COOLOFF;
    }

    /** R196 EntityAnimalWatcher.java:239-261 getCooloffForBlock。 */
    public int getCooloffForBlock() {
        if (pos == null || !(mob.level() instanceof ServerLevel level)) {
            return DEFAULT_COOLOFF;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir()) {
            return DEFAULT_COOLOFF;
        }
        int value = (int) (300.0f * state.getDestroySpeed(level, pos));
        if (ICPMMoonPhase.isBloodMoonDay(level)) {
            value /= 2; // R196 :247-249：狂暴减半
        }
        if (mob instanceof EarthElementalEntity elemental) {
            EarthElementalType type = elemental.getElementType();
            value /= (type == EarthElementalType.CLAY) ? 4
                    : (type == EarthElementalType.CLAY_HARDENED) ? 6 : 8;
        }
        ItemStack held = mob.getMainHandItem();
        if (!held.isEmpty() && ICPMToolProperties.INSTANCE.getToolCategory(held) != null) {
            float str = held.getDestroySpeed(state);
            value = (int) ((float) value / (1.0f + str * 0.5f));
        }
        return Math.max(1, value);
    }

    /** R196 EntityAnimalWatcher.java:68-132 partiallyDestroyBlock。 */
    public void partiallyDestroyBlock() {
        if (pos == null || !(mob.level() instanceof ServerLevel level)) {
            return;
        }
        if (!canDestroyBlock(pos)) {
            cancelBlockDestruction();
            return;
        }
        BlockPos target = pos;
        BlockState state = level.getBlockState(target);
        // R196 :78-81：挖仙人掌反伤 1.0
        if (state.is(Blocks.CACTUS) && !isHoldingItemThatPreventsDigging()) {
            mob.hurtServer(level, level.damageSources().cactus(), 1.0f);
        }
        if (++this.progress < PROGRESS_TO_BREAK) {
            this.destroying = true;
        } else {
            this.progress = -1;
            boolean glass = isGlass(state);
            if (glass) {
                level.levelEvent(2001, target, Block.getId(state));
            }
            level.destroyBlock(target, true, mob, 0);
            // R196 :94-103：若上方是可掉落方块，3×1×3 内近战 AI 攻击冷却至少暂停 10 tick
            if (blockWillFall(level, target.above())) {
                AABB bb = mob.getBoundingBox().inflate(3.0, 1.0, 3.0);
                for (LivingEntity living : level.getEntitiesOfClass(LivingEntity.class, bb)) {
                    if (!(living instanceof Mob nearbyMob)) {
                        continue;
                    }
                    GoalSelector gs = MobGoalSelectorAccess.get(nearbyMob);
                    if (gs == null) {
                        continue;
                    }
                    for (WrappedGoal wrapped : gs.getAvailableGoals()) {
                        if (wrapped.getGoal() instanceof MeleeAttackGoal melee) {
                            int ticks = ((MeleeAttackGoalAccess) melee).icpm$getTicksUntilNextAttack();
                            if (ticks < 10) {
                                ((MeleeAttackGoalAccess) melee).icpm$setTicksUntilNextAttack(10);
                            }
                        }
                    }
                }
            }
            ItemStack held = mob.getMainHandItem();
            if (!held.isEmpty()) {
                held.hurtAndBreak(1, mob, InteractionHand.MAIN_HAND); // R196 :105-107 手持工具损耗
            }
            this.destroying = false;
            this.cooloff = DEFAULT_COOLOFF;
            int footY = mob.blockPosition().getY();
            BlockPos above = target.above();
            BlockState aboveState = level.getBlockState(above);
            if (aboveState.getBlock() instanceof FallingBlock) {
                this.destroying = true;
                this.pauseTicks = 10;
            } else if (!aboveState.isAir() && !blockWillFall(level, above)) {
                int nextY = (target.getY() == footY && canDestroyBlock(above)) ? above.getY() : target.getY() - 1;
                this.pos = new BlockPos(target.getX(), nextY, target.getZ());
                this.destroying = true;
                this.pauseTicks = 10;
            } else if (target.getY() == footY + 1
                    && !isAirOrPassable(level, mob.blockPosition().above(2))
                    && canDestroyBlock(target.below())) {
                this.pos = target.below();
                this.destroying = true;
                this.pauseTicks = 10;
            }
            // R196 :126-131：玻璃放地方音（音量 3.0），其余 2001 音效
            if (glass) {
                level.playSound(null, target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5,
                        SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 3.0f, 1.0f);
            } else {
                level.levelEvent(2001, target, Block.getId(state));
            }
            return;
        }
        level.destroyBlockProgress(mob.getId(), target, Math.min(PROGRESS_TO_BREAK, progress));
    }

    /** R196 EntityAnimalWatcher.java:63-66。 */
    public static boolean blockWillFall(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        return block instanceof FallingBlock
                || block == Blocks.CACTUS
                || block == Blocks.TORCH
                || block == Blocks.REDSTONE_TORCH
                || block == Blocks.SNOW;
    }

    /** R196 Material.glass 的 1.21.11 等价。 */
    private static boolean isGlass(BlockState state) {
        return state.is(Blocks.GLASS)
                || state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassBlock
                || state.getBlock() instanceof net.minecraft.world.level.block.StainedGlassPaneBlock
                || state.is(Blocks.GLASS_PANE) || state.is(Blocks.TINTED_GLASS);
    }

    private static boolean isAirOrPassable(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.isAir() || state.is(net.minecraft.tags.BlockTags.FLOWERS)
                || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.VINE) || state.is(Blocks.LILY_PAD);
    }

    /** R196 EntityAIWatchAnimal.updateTask 的等价调度（每 tick 由 Goal 调用）。 */
    public void tickTask() {
        if (!destroying || pos == null) {
            return;
        }
        if (pauseTicks > 0) {
            --pauseTicks;
            return;
        }
        if (cooloff == 10) {
            mob.swing(InteractionHand.MAIN_HAND); // R196: cooloff == 10 时 swingArm()
        }
        if (--cooloff > 0) {
            return;
        }
        cooloff = getCooloffForBlock();
        partiallyDestroyBlock();
    }

    /** R196 EntityAnimalWatcher.onUpdate_ 的等价：挖掘中看向目标方块，失效则取消。 */
    public void tickLook() {
        if (destroying && pos != null && pauseTicks == 0) {
            mob.getLookControl().setLookAt(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10.0f, mob.getMaxHeadXRot());
            if (!canDestroyBlock(pos)) {
                cancelBlockDestruction();
            }
        }
    }
}
