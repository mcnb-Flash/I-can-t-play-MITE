package name.icpm.common

import name.icpm.ICPMItems
import name.icpm.item.ICPMBucketItem
import name.icpm.item.ICPMToolProperties
import net.minecraft.tags.ItemTags
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.material.Fluids

/**
 * R196 燃料表（燃烧时长 + 热量等级）。
 *
 * 判决源（1.6.4 MITE R196 反编译）：
 * - `Item.getBurnTime` —— Item.java:1453-1479：纸 25 / 粪便 100 / 木棍·箭 100 /
 *     书·书与笔·成书·附魔书 100 / 木门 400 / 烈焰棒 2400 / 任何木材材质物品 200 / 任何纸材质物品 50
 * - `Item.getHeatLevel` —— Item.java:1481-1486：烈焰棒 4，其余「能烧就是 1」
 * - `ItemBlock.getBurnTime` —— ItemBlock.java:167-191：原木 1600 / 木板·木按钮 400 /
 *     木台阶·树苗·枯灌木 200 / 火把·红石火把 800 / 任何木材材质方块 400 / 煤炭块 16000
 * - `ItemBlock.getHeatLevel` —— ItemBlock.java:194-197：煤炭块 2
 * - `ItemCoal` —— 煤炭与木炭都是 1600；煤炭热量 2、木炭热量 1
 * - `ItemTool` —— ItemTool.java:277-279：木材质工具 200，含木柄的其它材质工具 100
 * - `ItemBucket` —— 装岩浆的容器 3200、热量 3
 * - `ItemBowl` —— 空木碗 200
 * - `ItemBoat` —— 船 1200
 *
 * 接线点（Forge 1.20.1）：原版熔炉燃料由 `AbstractFurnaceBlockEntity.getBurnDuration` 决定，
 * 需 `FurnaceFuelMixin`（mixin 批）改写；ICPM 熔炉的燃烧时长 / 热量等级直接调用本类。
 *
 * 两条已记录的偏离（有意为之，勿当 bug「修」）：
 * 1. R196 时代不存在的 1.20 新物品原版认为可烧，本类不返回 0 去禁用 ——
 *    即只有在 R196 明确给出 > 0 的条目上才覆盖原版值。
 * 2. R196 的「任何木材材质物品 → 200 / 纸材质 → 50」按 Material 体系判定，1.20.1 无对应概念，
 *    此处用标签集合近似，纸材质仅取地图。
 */
object ICPMFuelValues {

    /** 是否属于「木材材质」的物品（R196 `hasMaterial(Material.wood)` 的近似）。 */
    private fun isWooden(stack: ItemStack): Boolean {
        return stack.`is`(ItemTags.PLANKS)
                || stack.`is`(ItemTags.LOGS)
                || stack.`is`(ItemTags.SAPLINGS)
                || stack.`is`(ItemTags.WOODEN_SLABS)
                || stack.`is`(ItemTags.WOODEN_STAIRS)
                || stack.`is`(ItemTags.WOODEN_FENCES)
                || stack.`is`(ItemTags.FENCE_GATES)
                || stack.`is`(ItemTags.WOODEN_DOORS)
                || stack.`is`(ItemTags.WOODEN_TRAPDOORS)
                || stack.`is`(ItemTags.WOODEN_BUTTONS)
                || stack.`is`(ItemTags.WOODEN_PRESSURE_PLATES)
                || stack.`is`(ItemTags.BOATS)
                || stack.`is`(ItemTags.SIGNS)
                || stack.`is`(ItemTags.HANGING_SIGNS)
    }

    /** ICPM / 原版岩浆容器（R196 `ItemBucket.contains(Material.lava)`）。 */
    private fun isLavaVessel(stack: ItemStack): Boolean {
        val item = stack.item
        if (item == Items.LAVA_BUCKET) {
            return true
        }
        return item is ICPMBucketItem && item.getContent() == Fluids.LAVA
    }

    /** 箭类（R196 `instanceof ItemArrow`）。 */
    private fun isArrow(stack: ItemStack): Boolean {
        val item = stack.item
        return item == Items.ARROW || item == Items.SPECTRAL_ARROW || item == Items.TIPPED_ARROW
    }

    /**
     * 燃烧时长（tick）。返回 0 表示「R196 未定义为燃料」—— 调用方此时应保留原版判定，
     * 不要据此禁用原版燃料（见类注释的偏离 1）。
     */
    @JvmStatic
    fun burnTime(stack: ItemStack?): Int {
        if (stack == null || stack.isEmpty) {
            return 0
        }
        val item = stack.item

        // ===== 各类覆写了 getBurnTime 的物品（优先级高于基类表）=====
        // ItemBucket.java:255 —— 装岩浆的容器 3200（与容器材质无关）
        if (isLavaVessel(stack)) {
            return 3200
        }
        // ItemBoat.java:90 —— 船 1200
        if (stack.`is`(ItemTags.BOATS)) {
            return 1200
        }
        // ItemBowl.java:121 —— 空木碗 200
        if (item == Items.BOWL) {
            return 200
        }
        // ItemTool.java:277 —— 木材质工具 200，含木柄的其它材质工具 100
        if (ICPMToolProperties.isICPMTool(stack)) {
            val material = ICPMToolProperties.getToolMaterial(stack)
            return if (material == ICPMToolProperties.ToolMaterial.WOOD) 200 else 100
        }

        // ===== Item.getBurnTime（Item.java:1453）=====
        if (item == Items.PAPER) {
            return 25
        }
        if (item == ICPMItems.MANURE.get()) {
            return 100
        }
        if (item == Items.STICK || isArrow(stack)) {
            return 100
        }
        if (item == Items.BOOK || item == Items.WRITABLE_BOOK
            || item == Items.WRITTEN_BOOK || item == Items.ENCHANTED_BOOK
        ) {
            return 100
        }
        if (stack.`is`(ItemTags.WOODEN_DOORS)) {
            return 400
        }
        if (item == Items.BLAZE_ROD) {
            return 2400
        }

        // ===== ItemBlock.getBurnTime（ItemBlock.java:167）—— 方块物品 =====
        if (item is BlockItem) {
            if (stack.`is`(ItemTags.LOGS)) {
                return 1600 // R196 Block.wood
            }
            if (stack.`is`(ItemTags.PLANKS) || stack.`is`(ItemTags.WOODEN_BUTTONS)) {
                return 400  // R196 Block.planks / woodenButton
            }
            if (stack.`is`(ItemTags.WOODEN_SLABS)
                || stack.`is`(ItemTags.SAPLINGS)
                || item == Items.DEAD_BUSH
            ) {
                return 200  // R196 Block.woodSingleSlab / sapling / deadBush
            }
            // 挂墙火把与普通火把共用同一个物品（WALL_TORCH 只是方块 id，无 Items 常量），
            // 故物品级只需判这三个。
            if (item == Items.TORCH || item == Items.REDSTONE_TORCH || item == Items.SOUL_TORCH) {
                return 800  // R196 Block.torchWood / BlockRedstoneTorch（灵魂火把为同类延展）
            }
            if (item == Items.COAL_BLOCK) {
                return 16000 // R196 Block.coalBlock
            }
            if (isWooden(stack)) {
                return 400  // R196 「任何木材材质方块」
            }
            return 0
        }

        // ===== 物品侧兜底（Item.java:1472-1477）=====
        if (isWooden(stack)) {
            return 200
        }
        if (item == Items.MAP || item == Items.FILLED_MAP) {
            return 50 // R196 「任何纸材质物品」（仅取地图近似）
        }
        return 0
    }

    /**
     * 热量等级（R196 `getHeatLevel`）：烈焰棒 4 / 岩浆容器 3 / 煤炭与煤炭块 2 / 木炭 1 /
     * 其余能烧即 1 / 不能烧为 0。
     */
    @JvmStatic
    fun heatLevel(stack: ItemStack?): Int {
        if (stack == null || stack.isEmpty) {
            return 0
        }
        val item = stack.item
        if (item == Items.BLAZE_ROD) {
            return 4
        }
        if (isLavaVessel(stack)) {
            return 3
        }
        if (item == Items.COAL || item == Items.COAL_BLOCK) {
            return 2
        }
        if (item == Items.CHARCOAL) {
            return 1
        }
        return if (burnTime(stack) > 0) 1 else 0
    }
}
