package name.icpm.entity.ai

import name.icpm.item.ICPMToolProperties
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.BlockTags
import net.minecraft.tags.ItemTags
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.monster.Zombie
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.FallingBlock
import net.minecraft.world.level.block.state.BlockState

/**
 * R196「挖掘型怪物」挖掘状态机 —— {@code EntityAnimalWatcher} 的逐字段/逐公式忠实移植。
 *
 * R196 原文（src_deobf/.../EntityAnimalWatcher.java + EntityAIWatchAnimal.java）：
 * - 字段：is_destroying_block / destroy_block_x|y|z / destroy_block_progress /
 *     destroy_block_cooloff(初值 40) / destroy_pause_ticks；
 * - `isHoldingItemThatPreventsDigging()`：手持剑 / 短棒(Cudgel) / 镰刀(Scythe) → 禁止挖掘；
 * - `canDestroyBlock`：材料不要求工具，或持有对该方块 getStrVsBlock > 0 的有效工具，
 *     或属于硬编码白名单 → 可挖；液体与 null 一律不可挖；
 * - `getCooloffForBlock()`：cooloff = 300 × hardness，手持 ItemTool 时 cooloff /= (1 + strVsBlock × 0.5)；无方块时回落 40；
 * - 调度（EntityAIWatchAnimal.updateTask）：暂停中递减直接返回 → cooloff == 10 时挥手臂 →
 *     递减 cooloff，未到 0 返回 → 否则 cooloff = getCooloffForBlock() 并 partiallyDestroyBlock()；
 * - `partiallyDestroyBlock()`：++progress，progress < 10 只更新裂纹；
 *     >= 10 时掉落 + 置空 + 播放 2001 音效 + 重置进度，并按上方方块决定是否带 10 tick 暂停继续挖。
 *
 * 1.20.1 等价映射：R196 `Material.requiresTool` → `state.requiresCorrectToolForDrops()`；
 * R196 `getStrVsBlock` → `stack.getDestroySpeed(state)`。
 */
class R196BlockDigger(private val mob: Mob) {

    /** R196 destroy_block_cooloff 初值。 */
    private var cooloff = DEFAULT_COOLOFF
    private var progress = -1
    private var destroying = false
    private var pos: BlockPos? = null
    private var pauseTicks = 0

    fun isDestroying(): Boolean = destroying

    fun pos(): BlockPos? = pos

    // ==================== R196 判定 ====================

    /** R196 EntityAnimalWatcher.isHoldingItemThatPreventsDigging：剑 / 短棒 / 镰刀 禁止挖掘。 */
    fun isHoldingItemThatPreventsDigging(): Boolean {
        val held = mob.mainHandItem
        if (held.isEmpty) {
            return false
        }
        // 1.20.1 用 #minecraft:swords 物品标签判定剑
        if (held.`is`(ItemTags.SWORDS)) {
            return true
        }
        val cat = ICPMToolProperties.getToolCategory(held)
        return cat == ICPMToolProperties.ToolCategory.CUDGEL
                || cat == ICPMToolProperties.ToolCategory.SCYTHE
    }

    /**
     * R196 `EntityZombie.isDiggingEnabled:412-420`：
     * 非"禁挖物品" 且（聪明 ‖ 狂热 ‖ 手持工具）。丧尸/矿工僵尸共用此语义。
     */
    fun isDiggingEnabled(): Boolean {
        if (isHoldingItemThatPreventsDigging()) {
            return false
        }
        if (mob is Zombie && ZombieMiteState.get(mob).smart) {
            return true
        }
        // R196: getHeldItem() instanceof ItemTool → 用 ICPM 工具分类等价判定
        return ICPMToolProperties.getToolCategory(mob.mainHandItem) != null
    }

    /** 是否持有对该方块"有效"的工具（R196 has_effective_tool：ItemTool 且 getStrVsBlock > 0）。 */
    fun hasEffectiveTool(state: BlockState): Boolean {
        val held = mob.mainHandItem
        if (held.isEmpty || ICPMToolProperties.getToolCategory(held) == null) {
            return false
        }
        return held.getDestroySpeed(state) > 1.0f
    }

    /** R196 硬编码白名单：即使材料 requiresTool 也照挖的方块。 */
    private fun isWhitelisted(state: BlockState): Boolean {
        return state.`is`(Blocks.SAND) || state.`is`(Blocks.DIRT) || state.`is`(Blocks.GRASS_BLOCK)
                || state.`is`(Blocks.GRAVEL) || state.`is`(Blocks.SNOW_BLOCK) || state.`is`(Blocks.FARMLAND)
                || state.`is`(Blocks.CLAY) || state.`is`(BlockTags.LEAVES)
                || state.`is`(BlockTags.WOOL)
                || state.`is`(Blocks.SPONGE) || state.`is`(Blocks.PUMPKIN) || state.`is`(Blocks.MELON)
                || state.`is`(Blocks.MYCELIUM) || state.`is`(Blocks.HAY_BLOCK) || state.`is`(Blocks.GLASS_PANE)
                || state.`is`(Blocks.CACTUS) || state.`is`(Blocks.CARVED_PUMPKIN) || state.`is`(Blocks.JACK_O_LANTERN)
                || state.`is`(Blocks.COARSE_DIRT) || state.`is`(Blocks.PODZOL) || state.`is`(Blocks.SOUL_SAND)
                || state.`is`(Blocks.SOUL_SOIL) || state.`is`(Blocks.MOSS_BLOCK) || state.`is`(Blocks.COCOA)
    }

    /**
     * R196 canDestroyBlock(x,y,z,check_clipping) 的判定主体（视觉/碰撞裁剪在 1.20.1 由寻路与
     * 方块形状自然处理，此处保留材料/工具/白名单三条核心规则）。
     */
    fun canDestroyBlock(p: BlockPos?): Boolean {
        if (p == null || mob.level() !is ServerLevel) {
            return false
        }
        val level = mob.level() as ServerLevel
        val state = level.getBlockState(p)
        if (state.isAir || state.liquid()) {
            return false
        }
        val hardness = state.getDestroySpeed(level, p)
        if (hardness < 0.0f) {
            return false // 基岩/屏障等：R196 由 getBlockHardness < 0 排除
        }
        // R196: !requiresTool || has_effective_tool || 白名单
        if (!state.requiresCorrectToolForDrops() || hasEffectiveTool(state) || isWhitelisted(state)) {
            return true
        }
        return false
    }

    // ==================== R196 调度 ====================

    /** R196 setBlockToDig：设置挖掘目标并重置进度。 */
    fun setBlockToDig(p: BlockPos): Boolean {
        if (!canDestroyBlock(p)) {
            return false
        }
        this.destroying = true
        if (p == this.pos) {
            return true
        }
        this.progress = -1
        this.pos = p
        return true
    }

    /** R196 cancelBlockDestruction：清除裂纹、复位冷却。 */
    fun cancelBlockDestruction() {
        if (!destroying) {
            return
        }
        val p = pos
        if (p != null && mob.level() is ServerLevel) {
            (mob.level() as ServerLevel).destroyBlockProgress(mob.id, p, -1)
        }
        this.destroying = false
        this.progress = -1
        this.cooloff = DEFAULT_COOLOFF
    }

    /** R196 getCooloffForBlock：(300 × hardness) ÷ (1 + strVsBlock × 0.5)，无方块时 40。 */
    fun getCooloffForBlock(): Int {
        val p = pos
        if (p == null || mob.level() !is ServerLevel) {
            return DEFAULT_COOLOFF
        }
        val level = mob.level() as ServerLevel
        val state = level.getBlockState(p)
        if (state.isAir) {
            return DEFAULT_COOLOFF
        }
        var value = (300.0f * state.getDestroySpeed(level, p)).toInt()
        val held: ItemStack = mob.mainHandItem
        if (!held.isEmpty && ICPMToolProperties.getToolCategory(held) != null) {
            val str = held.getDestroySpeed(state)
            value = (value / (1.0f + str * 0.5f)).toInt()
        }
        return maxOf(1, value)
    }

    /** R196 partiallyDestroyBlock：进度 +1；满 10 时破坏方块并处理上方/下方续挖。 */
    fun partiallyDestroyBlock() {
        val p = pos
        if (p == null || mob.level() !is ServerLevel) {
            return
        }
        val level = mob.level() as ServerLevel
        if (!canDestroyBlock(p)) {
            cancelBlockDestruction()
            return
        }
        val state = level.getBlockState(p)
        if (++this.progress < PROGRESS_TO_BREAK) {
            this.destroying = true
        } else {
            this.progress = -1
            level.levelEvent(2001, p, Block.getId(state)) // 破坏音效/粒子（R196 playAuxSFX 2001）
            level.destroyBlock(p, true, mob, 0)           // 掉落（R196 dropBlockAsEntityItem + setBlockToAir）
            this.destroying = false
            val above = p.above()
            val aboveState = level.getBlockState(above)
            // R196：上方为下落方块 → 带 10 tick 暂停继续处理（此处简化为重置冷却）
            if (aboveState.block is FallingBlock) {
                this.destroying = true
                this.pauseTicks = 10
            }
            this.cooloff = DEFAULT_COOLOFF
            return
        }
        level.destroyBlockProgress(mob.id, p, minOf(PROGRESS_TO_BREAK, progress))
    }

    /** R196 EntityAIWatchAnimal.updateTask 的等价调度（每 tick 由 Goal 调用）。 */
    fun tickTask() {
        if (!destroying || pos == null) {
            return
        }
        if (pauseTicks > 0) {
            --pauseTicks
            return
        }
        if (cooloff == 10) {
            mob.swing(InteractionHand.MAIN_HAND) // R196: cooloff == 10 时 swingArm()
        }
        if (--cooloff > 0) {
            return
        }
        cooloff = getCooloffForBlock()
        partiallyDestroyBlock()
    }

    /** R196 EntityAnimalWatcher.onUpdate_ 的等价：挖掘中看向目标方块，失效则取消。 */
    fun tickLook() {
        val p = pos
        if (destroying && p != null && pauseTicks == 0) {
            mob.lookControl.setLookAt(p.x + 0.5, p.y + 0.5, p.z + 0.5, 10.0f, mob.maxHeadXRot.toFloat())
            if (!canDestroyBlock(p)) {
                cancelBlockDestruction()
            }
        }
    }

    companion object {
        /** R196 destroy_block_cooloff 初值。 */
        const val DEFAULT_COOLOFF = 40

        /** R196 进度达到 10 即破坏方块（destroy_block_progress）。 */
        const val PROGRESS_TO_BREAK = 10
    }
}
