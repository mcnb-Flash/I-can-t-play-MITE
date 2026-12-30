package name.icpm.item

import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.SpawnEggItem
import net.minecraftforge.registries.ForgeRegistries

/**
 * 懒解析生成蛋（ICPM · Forge 1.20.1）。
 *
 * 背景：Forge 1.20.x 的注册事件顺序为 `RegisterEvent(ITEM)` 早于 `RegisterEvent(ENTITY_TYPE)`，
 * 若生成蛋供应商在 ITEM 注册期调用实体 `RegistryObject.get()` 会返回 null，抛
 * "Registry Object not present: icpm:xxx"。
 *
 * 解决：构造期不取真实实体类型，只在 [getDefaultInstance] 把真实实体 id 写进 `EntityTag`；
 * `SpawnEggItem.getType(stack)` 优先读取 `EntityTag`，从而正确解析实体类型（使用期所有注册表已就绪）。
 *
 * 构造占位用原版已注册实体（CREEPER）以满足 `SpawnEggItem` 构造约束，仅作缺省回退，
 * 实际生成完全以 `EntityTag` 为准。
 */
class IcpmSpawnEggItem(
    entityId: ResourceLocation,
    primaryColor: Int,
    secondaryColor: Int,
    properties: net.minecraft.world.item.Item.Properties
) : SpawnEggItem(PLACEHOLDER, primaryColor, secondaryColor, properties) {

    private val entityTagId: String = entityId.toString()

    override fun getDefaultInstance(): ItemStack {
        val stack = super.getDefaultInstance()
        stack.orCreateTag.putString("EntityTag", entityTagId)
        return stack
    }

    companion object {
        // 占位实体类型：原版 CREEPER 在构造期（内置注册表）已就绪，满足 SpawnEggItem 构造约束。
        // 提取到 companion val 以规避 Kotlin 编译器在委托构造函数调用内对强制转换的 FIR 内崩溃。
        private val PLACEHOLDER: EntityType<out Mob> =
            ForgeRegistries.ENTITY_TYPES.getValue(ResourceLocation("minecraft", "creeper"))
                as EntityType<out Mob>
    }
}
