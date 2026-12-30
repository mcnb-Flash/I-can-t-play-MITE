package name.icpm.common

/**
 * ICPM 工具规则数据（从 mixin 包拆出；Forge 1.20.1）。
 *
 * ToolType / ToolInfo / BlockRequirement 集中放普通包，供 mixin / 挖掘逻辑经 import 引用。
 */
object ICPMToolRulesData {

    enum class ToolType { HAND, PICKAXE, AXE, SHOVEL, HOE }

    data class ToolInfo(val type: ToolType, val level: Float)

    data class BlockRequirement(val toolType: ToolType, val level: Float, val requiresTool: Boolean)
}
