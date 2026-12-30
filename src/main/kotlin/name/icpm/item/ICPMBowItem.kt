package name.icpm.item

import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.entity.projectile.AbstractArrow
import net.minecraft.world.item.ArrowItem
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.Level

/**
 * ICPM 强化弓（Forge 1.20.1）。
 *
 * 1.20.1 的 [BowItem] 没有 1.21 的 `shootProjectile` 钩子，所以这里整体重写
 * `releaseUsing`，在 `shootFromRotation` 的初速上乘 [velocityMultiplier] 实现
 * ancient_metal_bow(×1.1) / mithril_bow(×1.25) / netherite_bow(×1.4) 的强化。
 * 其余抛竿/收线/耐久/附魔（power/punch/flame/infinity）完全沿用原版逻辑。
 */
class ICPMBowItem(
    private val velocityMultiplier: Float,
    properties: Properties
) : BowItem(properties) {

    override fun releaseUsing(stack: ItemStack, level: Level, shooter: LivingEntity, timeLeft: Int) {
        if (shooter !is Player) return
        val player = shooter

        val infinity = EnchantmentHelper.getTagEnchantmentLevel(Enchantments.INFINITY_ARROWS, stack) > 0
        val creative = player.abilities.instabuild
        val creativeOrInfinity = creative || infinity

        var projectile = player.getProjectile(stack)
        if (projectile.isEmpty && creativeOrInfinity) projectile = ItemStack(Items.ARROW)
        if (projectile.isEmpty && !creativeOrInfinity) return

        val charge = getUseDuration(stack) - timeLeft
        val power = BowItem.getPowerForTime(charge)
        if (power < 0.1f) return

        val isInfiniteArrow = creativeOrInfinity && projectile.`is`(Items.ARROW)

        if (!level.isClientSide) {
            val arrowItem: ArrowItem = (projectile.item as? ArrowItem) ?: Items.ARROW as ArrowItem
            var arrow = arrowItem.createArrow(level, projectile, player)
            arrow = customArrow(arrow)
            arrow.shootFromRotation(player, player.xRot, player.yRot, 0.0f, power * 3.0f * velocityMultiplier, 1.0f)

            val powerEnch = EnchantmentHelper.getTagEnchantmentLevel(Enchantments.POWER_ARROWS, stack)
            if (powerEnch > 0) arrow.setBaseDamage(arrow.getBaseDamage() + powerEnch * 0.5 + 0.5)
            val punch = EnchantmentHelper.getTagEnchantmentLevel(Enchantments.PUNCH_ARROWS, stack)
            if (punch > 0) arrow.setKnockback(punch)
            if (EnchantmentHelper.getTagEnchantmentLevel(Enchantments.FLAMING_ARROWS, stack) > 0) arrow.setSecondsOnFire(100)

            stack.hurtAndBreak(1, player) { it.broadcastBreakEvent(player.usedItemHand) }
            if (isInfiniteArrow || (creative && projectile.`is`(Items.ARROW))) {
                arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY
            }
            level.addFreshEntity(arrow)
        }

        level.playSound(
            null, player.x, player.y, player.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS,
            1.0f, 1.0f / (level.random.nextFloat() * 0.4f + 1.2f) + power * 0.5f
        )

        if (!isInfiniteArrow && !creative) {
            projectile.shrink(1)
            if (projectile.isEmpty) player.inventory.removeItem(projectile)
        }
    }
}
