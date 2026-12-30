package name.icpm.item

import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.ItemUtils
import net.minecraft.world.level.Level

/**
 * ICPM 牛奶桶（Forge 1.20.1 移植）：饮用后清除状态效果并返还本金属空桶。
 *
 * 仅服务端执行效果；物品变换通过 [ItemUtils.createFilledResult] 同步，
 * 只有成功时才消耗原桶，避免交互后桶消失。
 */
class ICPMMilkBucketItem(private val metal: String, properties: Properties) : Item(properties.stacksTo(1)) {

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(hand)
        if (!level.isClientSide) {
            player.removeAllEffects()
            player.playSound(SoundEvents.BUCKET_EMPTY, 1.0f, 1.0f)
        }
        val empty = ICPMBuckets.emptyOf(metal) ?: return InteractionResultHolder.pass(stack)
        val result = ItemStack(empty)
        val transformed = ItemUtils.createFilledResult(stack, player, result)
        player.setItemInHand(hand, transformed)
        return InteractionResultHolder.success(transformed)
    }
}
