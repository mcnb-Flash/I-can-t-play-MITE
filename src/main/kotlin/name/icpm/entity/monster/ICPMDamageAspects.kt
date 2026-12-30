package name.icpm.entity.monster

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.projectile.AbstractArrow
import net.minecraft.world.item.ItemStack

/**
 * 复制 R196 伤害"属性"判定：银 / 魔法 属性决定灰黑史莱姆、暗影、夜翼、尸妖等能否被伤害。
 * 1.20.1 的 [DamageTypes.MAGIC] 仅限药水/潮涌/守卫者，附魔武器产生的是普通 mob 伤害，
 * 故直接检查攻击者手中武器本身是否被附魔 / 是否银制。
 */
object ICPMDamageAspects {

    fun hasMagicAspect(source: DamageSource): Boolean {
        if (source.`is`(DamageTypes.MAGIC) || source.`is`(DamageTypes.INDIRECT_MAGIC)) return true
        return anyAttackerItem(source) { it.isEnchanted }
    }

    fun hasSilverAspect(source: DamageSource): Boolean =
        anyAttackerItem(source) { isSilverStack(it) }

    private inline fun anyAttackerItem(source: DamageSource, predicate: (ItemStack) -> Boolean): Boolean {
        val direct = source.directEntity
        if (direct is AbstractArrow) {
            val owner = direct.owner
            if (owner is LivingEntity && (predicate(owner.mainHandItem) || predicate(owner.offhandItem))) return true
            return false
        }
        val attacker = source.entity
        if (attacker is LivingEntity) return predicate(attacker.mainHandItem) || predicate(attacker.offhandItem)
        return false
    }

    private fun isSilverStack(stack: ItemStack): Boolean {
        if (stack.isEmpty) return false
        val key = BuiltInRegistries.ITEM.getKey(stack.item)
        return key != null && key.path.contains("silver")
    }
}
