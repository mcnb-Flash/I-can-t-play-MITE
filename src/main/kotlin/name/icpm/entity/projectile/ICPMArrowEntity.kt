package name.icpm.entity.projectile

import name.icpm.ICPMItems
import name.icpm.item.ICPMArrowItem
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.projectile.AbstractArrow
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.phys.BlockHitResult

/**
 * ICPM 自定义箭矢实体（1.20.1）。
 * - damage 由 ICPMArrowItem 经 setBaseDamage 决定
 * - 落地按 recoverChance 决定保留/消失
 * 1.20.1 的 AbstractArrow 没有 weaponStack 构造器也没有 getPickupItem 的默认实现差异，
 * 用自有字段携带箭物品栈，getPickupItem 返回它。
 */
class ICPMArrowEntity : AbstractArrow {

    private var arrowStack: ItemStack = ItemStack.EMPTY

    constructor(type: EntityType<ICPMArrowEntity>, level: Level) : super(type, level)

    constructor(type: EntityType<ICPMArrowEntity>, level: Level, shooter: LivingEntity, stack: ItemStack) :
        super(type, shooter, level) {
        arrowStack = stack.copy()
    }

    override fun getPickupItem(): ItemStack =
        if (arrowStack.isEmpty) ItemStack(ICPMItems.FLINT_ARROW.get()) else arrowStack.copy()

    override fun onHitBlock(hitResult: BlockHitResult) {
        if (level() is net.minecraft.server.level.ServerLevel) {
            val recoverChance = (arrowStack.item as? ICPMArrowItem)?.recoverChance ?: 1.0f
            if (random.nextFloat() > recoverChance) {
                discard()
                return
            }
        }
        super.onHitBlock(hitResult)
    }

    companion object {
        fun create(level: Level, shooter: LivingEntity, stack: ItemStack): ICPMArrowEntity =
            ICPMArrowEntity(name.icpm.entity.ICPMEntities.ICPM_ARROW.get(), level, shooter, stack)
    }
}
