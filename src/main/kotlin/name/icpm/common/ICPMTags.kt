package name.icpm.common

import name.icpm.ICPM
import net.minecraft.resources.ResourceLocation
import net.minecraft.tags.TagKey
import net.minecraft.world.level.block.Block

/**
 * ICPM 数据标签（Forge 1.20.1）。
 */
object ICPMTags {

    /** 燃烧方块（火 / 灵魂火 / 火花）——用于火焰烧肉等"持续受火焰伤害"检测。 */
    val BURNING_BLOCKS: TagKey<Block> = TagKey.create(
        net.minecraft.core.registries.Registries.BLOCK,
        ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "burning_blocks")
    )
}
