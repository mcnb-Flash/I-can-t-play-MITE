package name.icpm.item

import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.BucketItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.material.Fluid

/**
 * ICPM 多级桶（Forge 1.20.1 移植）。
 *
 * 与原版 BucketItem.use 行为一致，但接取 / 放置规则由 [ICPMBucketRules]（R196 水源·桶机制）接管：
 *  - 空桶对水 / 岩浆源取水后返回本金属对应的水 / 岩浆桶；
 *  - 水 / 岩浆桶放置流体后返回本金属的空桶。
 * 物品变换通过 ItemUtils 同步，仅当成功时才消耗原桶。
 */
class ICPMBucketItem(
    private val content: Fluid,
    private val metal: String,
    properties: Properties
) : BucketItem(content, properties.stacksTo(1)) {

    /** 当前桶所盛装的流体（1.20.1 BucketItem 无公开 getter，此处自行保存） */
    fun getContent(): Fluid = content

    /** 当前桶的金属类型（燃料消耗后返还对应空桶用） */
    fun getMetal(): String = metal

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        // R196 水源·桶机制（见 ICPMBucketRules）
        return ICPMBucketRules.handleUse(level, player, hand)
    }
}
