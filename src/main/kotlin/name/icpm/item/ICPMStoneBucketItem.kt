package name.icpm.item

import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level

/**
 * ICPM 石桶（contents=stone；Forge 1.20.1 移植）。
 *
 * R196 忠实移植（ItemBucket.useOnBlock）：石桶**不可右键倒出 / 放置任何内容**，
 * 它只是「岩浆桶遇水冷却」后的产物（见冷却转换），可经砧 / 分解配方拆回空桶，或直接丢弃。
 * 历史上本类曾是"右键放置圆石"的搬运工具，与 R196 语义冲突，已移除该行为。
 */
class ICPMStoneBucketItem(private val metal: String, properties: Properties) : Item(properties.stacksTo(1)) {

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        // R196: contains(stone) → 右键无任何行为
        return InteractionResultHolder.fail(player.getItemInHand(hand))
    }
}
