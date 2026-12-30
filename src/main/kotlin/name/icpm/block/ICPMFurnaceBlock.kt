package name.icpm.block

import net.minecraft.world.level.block.FurnaceBlock

/**
 * ICPM 熔炉方块（1.20.1 简化版）。
 *
 * 完整 ICPM 熔炉系统（R196 BlockFurnace*：maxHeatLevel 限制可熔炼物、acceptsLargeItems 限制大件、
 * 自定义燃料值与自定义桶 ICPMBuckets / ICPMBucketItem）依赖一整套未移植子系统，忠实移植需先做自定义
 * 方块实体与燃料体系；此处先继承原版 [FurnaceBlock] 复用全部熔炼 / 界面逻辑，使各档熔炉（粘土 / 硬化粘土 /
 * 沙石 / 黑曜石 / 地狱岩）立即可用，仅材质 / 硬度 / 抗爆与 R196 一致。
 *
 * 热等级限制（如粘土熔炉不能烧大件、黑曜石熔炉才可烧秘银矿）将在后续「自定义熔炉 BE」批次补齐。
 */
class ICPMFurnaceBlock(
    val maxHeatLevel: Int,
    val acceptsLargeItems: Boolean,
    properties: Properties
) : FurnaceBlock(properties)
