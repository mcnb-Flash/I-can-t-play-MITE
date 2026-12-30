package name.icpm.item

import name.icpm.entity.ICPMEntities
import name.icpm.entity.projectile.GelatinousSphereEntity
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.InteractionResultHolder
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level

/**
 * R196 acd (GelatinousSphere) 移植：右击投掷凝胶球。
 * subtype: 0=史莱姆 1=胶体/琥珀 2=血块 3=酸 4=布丁
 *
 * 1.20.1 用 [ItemStack.shrink] 代替 1.21 的 `consume`。
 */
class GelatinousSphereItem(
    properties: Properties,
    val subtype: Int,
    val attackDamage: Float,
    val projectilePower: Float
) : Item(properties) {

    override fun use(level: Level, player: Player, interactionHand: InteractionHand): InteractionResultHolder<ItemStack> {
        val stack = player.getItemInHand(interactionHand)
        level.playSound(
            null, player.x, player.y, player.z,
            SoundEvents.SLIME_JUMP, SoundSource.NEUTRAL, 0.5f,
            0.4f / (level.random.nextFloat() * 0.4f + 0.8f)
        )
        if (!level.isClientSide) {
            val entity = GelatinousSphereEntity(ICPMEntities.GELATINOUS_SPHERE.get(), player, level, stack)
            entity.shootFromRotation(player, player.xRot, player.yRot, 0.0f, projectilePower, 1.0f)
            level.addFreshEntity(entity)
        }
        if (!player.abilities.instabuild) stack.shrink(1)
        return InteractionResultHolder.success(stack)
    }
}
