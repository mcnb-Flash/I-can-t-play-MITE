package name.icpm.item

import name.icpm.block.BlockMetalAnvil
import net.minecraft.network.chat.Component
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.Level

/**
 * 金属砧物品（对齐 R196 ItemAnvilBlock；Forge 1.20.1 移植）。
 *
 * R196 中 ItemAnvilBlock 是 IDamageableItem，砧的耐久值保存在物品自身；掉落时写入 item_damage，
 * 放置时恢复。本 mod 金属砧采用「变体方块 + 方块实体」架构（stage 由方块 id 表达），
 * 耐久权威值保存在方块实体的 damage 字段并写入 NBT（BlockEntityTag，1.20.1 无 DataComponents）
 * 持久化。为让玩家在物品栏直观看到砧的耐久，这里设置 maxDamage = 方块最大耐久，
 * 掉落时把方块实体的 damage 同步进 ItemStack.damage，放置时由 BE NBT 还原。
 */
class ICPMMetalAnvilItem(
    private val metalAnvilBlock: BlockMetalAnvil,
    properties: Item.Properties
) : BlockItem(metalAnvilBlock, properties.durability(metalAnvilBlock.maxDurability)) {

    override fun appendHoverText(
        stack: ItemStack,
        level: Level?,
        tooltipComponents: MutableList<Component>,
        tooltipFlag: TooltipFlag
    ) {
        super.appendHoverText(stack, level, tooltipComponents, tooltipFlag)

        val maxDurability = metalAnvilBlock.maxDurability
        val damage = stack.damageValue

        // 剩余耐久（R196：damage 越接近 maxDurability 越接近损坏）
        val remaining = maxOf(0, maxDurability - damage)

        // 中国惯例：剩余多 → 红（充足），剩余少 → 绿（危险）。耐久非涨跌，仅表示充足度：
        // 满 = 红，空 = 绿。
        val colorCode: String
        val ratio = remaining.toFloat() / maxDurability.toFloat()
        if (ratio > 0.5f) {
            colorCode = "§c" // 红：耐久充足
        } else if (ratio > 0.2f) {
            colorCode = "§6" // 橙黄：中等
        } else {
            colorCode = "§a" // 绿：即将损坏
        }

        tooltipComponents.add(
            Component.literal(colorCode + "砧耐久: " + remaining + "/" + maxDurability)
        )
    }

    companion object {
        /** 获取砧物品的当前磨损值（仅为展示 / 兼容用途）。 */
        fun getStoredDamage(stack: ItemStack): Int = stack.damageValue

        /** 把方块实体的 damage 写入掉落物品（真实计入物品数据）；BE 数据由 BlockEntityTag 另行保留。 */
        fun applyAnvilDamageToItem(drop: ItemStack, damage: Int) {
            drop.damageValue = damage
        }
    }
}
