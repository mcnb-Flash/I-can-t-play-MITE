package name.icpm.block

import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.StateDefinition
import net.minecraft.world.level.block.state.properties.IntegerProperty

/**
 * 符文石（R196 BlockRunestone，忠实移植）。
 *
 * - 16 个魔法名变体（Nul, Quas, Por, An, Nox, Flam, Vas, Des, Ort, Tym, Corp, Lor, Mani, Jux, Ylem, Sanct），
 *   存于 [VARIANT] 方块属性（0..15）。
 * - 黑曜石强度，可挖掘（注册进 mineable/pickaxe 标签）。
 * - 作为符文门框架 4 角时，4 角同金属符文石的变体组合成 seed，决定同维度内传送坐标（见 ICPMPortalHandler，后续批次）。
 */
class BlockRunestone(
    val metal: MetalType,
    properties: Properties
) : Block(properties) {

    enum class MetalType { MITHRIL, ADAMANTIUM, NETHERITE }

    companion object {
        /** 符文变体属性（0..15） */
        val VARIANT: IntegerProperty = IntegerProperty.create("variant", 0, 15)

        /** R196 BlockRunestone.magic_names（与源码顺序一致） */
        val MAGIC_NAMES = arrayOf(
            "Nul", "Quas", "Por", "An", "Nox", "Flam", "Vas", "Des",
            "Ort", "Tym", "Corp", "Lor", "Mani", "Jux", "Ylem", "Sanct"
        )

        /** R196 BlockRunestone.getMagicName */
        fun getMagicName(metadata: Int): String = MAGIC_NAMES[metadata and 15]
    }

    init {
        registerDefaultState(stateDefinition.any().setValue(VARIANT, 0))
    }

    override fun createBlockStateDefinition(builder: StateDefinition.Builder<Block, BlockState>) {
        builder.add(VARIANT)
    }
}
