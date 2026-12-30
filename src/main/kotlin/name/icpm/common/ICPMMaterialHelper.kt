package name.icpm.common

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.level.block.Block

/**
 * ICPM 方块材质工具（Forge 1.20.1）：根据方块 ID 返回对应的 [ICPMMaterial]。
 * 用于 ICPM 系统的耐久计算、护甲减免等。
 */
object ICPMMaterialHelper {

    fun getMaterialForBlock(block: Block): ICPMMaterial {
        val id: ResourceLocation = BuiltInRegistries.BLOCK.getKey(block)
        val name = id.path

        return when {
            name.contains("copper_ore") -> ICPMMaterials.copper
            name.contains("silver_ore") -> ICPMMaterials.silver
            name.contains("ancient_metal_ore") -> ICPMMaterials.ancient_metal
            name.contains("mithril_ore") -> ICPMMaterials.mithril
            name.contains("adamantium_ore") -> ICPMMaterials.adamantium
            name.contains("iron_ore") -> ICPMMaterials.iron
            name.contains("gold_ore") -> ICPMMaterials.gold
            name.contains("diamond_ore") -> ICPMMaterials.diamond
            name.contains("emerald_ore") -> ICPMMaterials.emerald
            name.contains("quartz_ore") || name.contains("nether_quartz_ore") -> ICPMMaterials.quartz
            name.contains("redstone_ore") -> ICPMMaterials.redstone
            name.contains("copper_block") -> ICPMMaterials.copper
            name.contains("silver_block") -> ICPMMaterials.silver
            name.contains("ancient_metal_block") -> ICPMMaterials.ancient_metal
            name.contains("mithril_block") -> ICPMMaterials.mithril
            name.contains("adamantium_block") -> ICPMMaterials.adamantium
            name.contains("iron_block") -> ICPMMaterials.iron
            name.contains("gold_block") -> ICPMMaterials.gold
            name.contains("diamond_block") -> ICPMMaterials.diamond
            name.contains("emerald_block") -> ICPMMaterials.emerald
            name.contains("obsidian") -> ICPMMaterials.obsidian
            name.contains("flint") -> ICPMMaterials.flint
            name.contains("glass") -> ICPMMaterials.glass
            name.contains("netherrack") || name.contains("nether_rack") -> ICPMMaterials.netherrack
            name.contains("anvil") -> ICPMMaterials.anvil
            name.contains("stone") || name.contains("cobblestone") || name.contains("granite") ||
                name.contains("diorite") || name.contains("andesite") || name.contains("deepslate") ||
                name.contains("dirt") || name.contains("sand") || name.contains("gravel") -> ICPMMaterials.stone
            else -> ICPMMaterials.stone
        }
    }

    /** 检查方块是否需要工具挖掘（ICPM 逻辑） */
    fun blockRequiresTool(block: Block): Boolean = getMaterialForBlock(block).requiresTool

    /** 获取方块最低挖掘等级 */
    fun getMinHarvestLevel(block: Block): Int = getMaterialForBlock(block).minHarvestLevel
}
