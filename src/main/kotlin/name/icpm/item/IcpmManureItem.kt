package name.icpm.item

import name.icpm.common.ICPMFarmlandFertility
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.Item
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks

/**
 * ICPM 粪便（1.6.4 ItemManure）— Forge 1.20.1 移植。
 *
 * - 燃料（burnTime 100，由燃烧逻辑提供）
 * - **只能给耕地增肥**：右键耕地（FarmBlock）提升土壤肥力（0-3 级），
 *   肥力越高作物生长越快。
 * - 不能催熟作物——催熟已移除，骨粉只能治疗患病作物。
 */
class IcpmManureItem(
    properties: Properties
) : Item(properties) {

    override fun useOn(context: UseOnContext): InteractionResult {
        val level = context.level
        val pos = context.clickedPos
        val state = level.getBlockState(pos)

        // 只对耕地生效
        if (state.`is`(Blocks.FARMLAND)) {
            val dim = level.dimension()
            // R196：只有**未施肥**的耕地才能施肥；已施肥时直接失败（不消耗、不触发效果）。
            if (ICPMFarmlandFertility.isFertilized(dim, pos)) {
                return InteractionResult.PASS
            }
            if (!level.isClientSide) {
                ICPMFarmlandFertility.add(dim, pos, 1)
                context.itemInHand.shrink(1)
                // 施肥粒子（绿色十字）
                level.levelEvent(2005, pos, 0)
            }
            return InteractionResult.SUCCESS
        }
        return InteractionResult.PASS
    }
}
