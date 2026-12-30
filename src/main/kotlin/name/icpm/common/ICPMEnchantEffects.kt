package name.icpm.common

import name.icpm.ICPM
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.enchantment.EnchantmentHelper
import net.minecraft.world.level.Level

/**
 * ICPM 附魔等级查询辅助（Forge 1.20.1）。
 *
 * 遍历物品自身附魔列表，按 ResourceLocation 精确匹配 icpm 命名空间下的附魔
 * （规避 registry/Holder 一致性问题；1.20.1 附魔为 NBT 存储，`getEnchantments` 直接给 Map）。
 */
object ICPMEnchantEffects {

    /** 单格物品的附魔等级（0 = 无） */
    fun level(level: Level, stack: ItemStack, path: String): Int = levelOf(stack, path)

    /** 单格物品的附魔等级（无需 Level 上下文，如弓拉弓时长等无 Level 入参的场景） */
    fun level(stack: ItemStack, path: String): Int = levelOf(stack, path)

    private fun levelOf(stack: ItemStack, path: String): Int {
        if (stack.isEmpty) return 0
        val target = ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, path)
        for ((enchant, lvl) in EnchantmentHelper.getEnchantments(stack)) {
            if (BuiltInRegistries.ENCHANTMENT.getKey(enchant) == target) return lvl
        }
        return 0
    }

    /** 全身装备中该附魔的最大等级（R196 getMaxEnchantmentLevel） */
    fun armorLevel(entity: LivingEntity, path: String): Int {
        var max = 0
        for (slot in EquipmentSlot.values()) {
            if (slot.type == EquipmentSlot.Type.ARMOR) {
                val lvl = level(entity.level(), entity.getItemBySlot(slot), path)
                if (lvl > max) max = lvl
            }
        }
        return max
    }

    /** R196 getEnchantmentLevelFraction：附魔等级分数（level/10） */
    fun fraction(level: Int): Float = level / 10.0f
}
