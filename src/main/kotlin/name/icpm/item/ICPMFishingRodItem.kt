package name.icpm.item

import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.FishingHook
import net.minecraft.world.item.FishingRodItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level

/**
 * ICPM 钓鱼竿（Forge 1.20.1）。
 *
 * 原版 [FishingRodItem.use] 的行为由 `Player.fishing` 是否为 null 二分：
 *   - 非 null → 只走「收线」分支，永远无法再抛竿；
 *   - null    → 才走「抛竿」分支。
 * 一旦玩家身上残留一个已失效的钩子引用（钩子被丢弃/换维度/生成失败等），
 * 右键就永远只能收线、抛不出去，表现为「鱼竿完全无法使用」且无报错。
 *
 * 这里在调用原版逻辑之前先把失效引用清掉，保证异常情况下鱼竿仍可用。
 * 其余抛竿/收线/耐久/统计全部沿用原版实现。
 */
class ICPMFishingRodItem(properties: Properties) : FishingRodItem(properties) {

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResultHolder<ItemStack> {
        val hook = player.fishing
        if (hook != null && isStale(player, hook)) {
            player.fishing = null
        }
        return super.use(level, player, hand)
    }

    /** 钩子是否已经是「玩家收不回来、但也还在占位」的僵尸引用。 */
    private fun isStale(player: Player, hook: FishingHook): Boolean {
        if (hook.isRemoved || !hook.isAlive) return true
        // 玩家换了维度，旧钩子不可能再被收线
        if (hook.level() !== player.level()) return true
        return false
    }
}
