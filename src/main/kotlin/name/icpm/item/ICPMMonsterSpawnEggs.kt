package name.icpm.item

import name.icpm.ICPM
import name.icpm.entity.ICPMEntities
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.resources.ResourceLocation
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.item.Item
import net.minecraft.world.item.SpawnEggItem

/**
 * ICPM 怪物生成蛋注册。
 *
 * 为 R196 中尚未拥有生成蛋的怪物补齐生成蛋：
 *   - 骷髅变种：长逝、长逝守卫、骨领主、湮灭骷髅
 *   - 蜘蛛变种：木蛛、洞窟蜘蛛、黑寡妇、相位蜘蛛、恶魔蜘蛛
 *   - 地狱犬
 *
 * 1.21.1 与 1.21.11 的差异：
 *   - 1.21.11 的 SpawnEggItem(Item.Properties) + Properties.spawnEgg(entityType)；
 *   - 1.21.1 的 SpawnEggItem(EntityType, backgroundColor, highlightColor, Properties)，
 *     两个颜色为 R196 无记录的展示色，按怪物主题取近似值（不影响任何机制）。
 */
object ICPMMonsterSpawnEggs {

    // ==================== 骷髅变种生成蛋 ====================
    val longdeadSpawnEgg: SpawnEggItem = register(
        "longdead_spawn_egg",
        egg(ICPMEntities.LONGDEAD, 0xC6C6B0, 0x8B8B7A)
    )
    val longdeadGuardianSpawnEgg: SpawnEggItem = register(
        "longdead_guardian_spawn_egg",
        egg(ICPMEntities.LONGDEAD_GUARDIAN, 0x6E6E5E, 0x3A3A32)
    )
    val boneLordSpawnEgg: SpawnEggItem = register(
        "bone_lord_spawn_egg",
        egg(ICPMEntities.BONE_LORD, 0x8A7B4F, 0x3A2F1A)
    )
    val annihilationSkeletonSpawnEgg: SpawnEggItem = register(
        "annihilation_skeleton_spawn_egg",
        egg(ICPMEntities.ANNIHILATION_SKELETON, 0x8E2F2F, 0x2A0E0E)
    )

    // ==================== 蜘蛛变种生成蛋 ====================
    val woodSpiderSpawnEgg: SpawnEggItem = register(
        "wood_spider_spawn_egg",
        egg(ICPMEntities.WOOD_SPIDER, 0x6B4F2A, 0x2E2013)
    )
    val caveSpiderVariantSpawnEgg: SpawnEggItem = register(
        "cave_spider_variant_spawn_egg",
        egg(ICPMEntities.CAVE_SPIDER_VARIANT, 0x2E6B5E, 0x0E2A24)
    )
    val blackWidowSpawnEgg: SpawnEggItem = register(
        "black_widow_spawn_egg",
        egg(ICPMEntities.BLACK_WIDOW, 0x1A1A1A, 0x8E1A1A)
    )
    val phaseSpiderSpawnEgg: SpawnEggItem = register(
        "phase_spider_spawn_egg",
        egg(ICPMEntities.PHASE_SPIDER, 0x6B2E8E, 0x2A0E3A)
    )
    val demonSpiderSpawnEgg: SpawnEggItem = register(
        "demon_spider_spawn_egg",
        egg(ICPMEntities.DEMON_SPIDER, 0x5E1A1A, 0x1A0808)
    )

    // ==================== 地狱犬生成蛋 ====================
    val hellhoundSpawnEgg: SpawnEggItem = register(
        "hellhound_spawn_egg",
        egg(ICPMEntities.HELLHOUND, 0xB85A1A, 0x3A1408)
    )

    // ==================== R196 补全怪物生成蛋（A 项） ====================
    val fireElementalSpawnEgg: SpawnEggItem = register(
        "fire_elemental_spawn_egg",
        egg(ICPMEntities.FIRE_ELEMENTAL, 0xE06A1A, 0x8E2A0E)
    )
    val infernalCreeperSpawnEgg: SpawnEggItem = register(
        "infernal_creeper_spawn_egg",
        egg(ICPMEntities.INFERNAL_CREEPER, 0x2E5E2A, 0x8E2A1A)
    )
    val direWolfSpawnEgg: SpawnEggItem = register(
        "dire_wolf_spawn_egg",
        egg(ICPMEntities.DIRE_WOLF, 0x5A6B7A, 0x2A3A4A)
    )
    val hoarySilverfishSpawnEgg: SpawnEggItem = register(
        "hoary_silverfish_spawn_egg",
        egg(ICPMEntities.HOARY_SILVERFISH, 0xB0AFA8, 0x6E6D68)
    )

    fun init() {
        // 物品在字段初始化时即注册
    }

    private fun egg(
        entityType: EntityType<out Mob>,
        backgroundColor: Int,
        highlightColor: Int
    ): SpawnEggItem = SpawnEggItem(entityType, backgroundColor, highlightColor, Item.Properties().stacksTo(64))

    private fun <T : Item> register(name: String, item: T): T {
        val key = ResourceKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, name))
        return Registry.register(BuiltInRegistries.ITEM, key, item)
    }
}
