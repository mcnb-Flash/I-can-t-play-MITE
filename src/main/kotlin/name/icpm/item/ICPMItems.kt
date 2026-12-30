package name.icpm.item

import name.icpm.ICPM
import net.minecraft.core.Registry
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceLocation
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.Item
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.AxeItem
import net.minecraft.world.item.ShovelItem
import net.minecraft.world.item.HoeItem
import net.minecraft.world.item.ShearsItem
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.AnimalArmorItem
import net.minecraft.world.item.DiggerItem
import net.minecraft.world.item.SwordItem
import net.minecraft.world.item.PickaxeItem
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.Tier
import net.minecraft.world.item.FishingRodItem
import net.minecraft.core.Holder
import net.minecraft.core.component.DataComponents
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.TagKey
import net.minecraft.world.item.Items
import name.icpm.common.ICPMFoodProperties
import net.minecraft.world.level.material.Fluids
import name.icpm.block.ICPMBlocks

/**
 * ICPM 物品注册
 *
 * 数值严格基于 ICPM R196 反编译源文件:
 *   - akc.getDamageVsEntity() — 材质伤害加成
 *   - xj.getBaseDamageVsEntity() — 工具基础伤害
 *   - xj.getMultipliedDurability() — 工具耐久公式 4 × 部件数 × 材质耐久 × 100
 *
 * 1.21.11 中 Item.Properties 必须通过 setId() 设置 id 才能正确注册
 */
object ICPMItems {

    // ==================== ICPM 自定义护甲材质 ====================
    // 基于 R196 源码的护甲防御值（单位：半心）
    private val SILVER_ARMOR_MAT = createArmorMaterial(
        "silver", mapOf(
            ArmorItem.Type.HELMET to 2,
            ArmorItem.Type.CHESTPLATE to 3,
            ArmorItem.Type.LEGGINGS to 2,
            ArmorItem.Type.BOOTS to 1
        ), 30, SoundEvents.ARMOR_EQUIP_GOLD, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_silver"))
    )
    private val ANCIENT_METAL_ARMOR_MAT = createArmorMaterial(
        "ancient_metal", mapOf(
            ArmorItem.Type.HELMET to 2,
            ArmorItem.Type.CHESTPLATE to 4,
            ArmorItem.Type.LEGGINGS to 3,
            ArmorItem.Type.BOOTS to 1
        ), 40, SoundEvents.ARMOR_EQUIP_IRON, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_ancient_metal"))
    )
    private val MITHRIL_ARMOR_MAT = createArmorMaterial(
        "mithril", mapOf(
            ArmorItem.Type.HELMET to 3,
            ArmorItem.Type.CHESTPLATE to 4,
            ArmorItem.Type.LEGGINGS to 3,
            ArmorItem.Type.BOOTS to 2
        ), 100, SoundEvents.ARMOR_EQUIP_DIAMOND, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_mithril"))
    )
    private val ADAMANTIUM_ARMOR_MAT = createArmorMaterial(
        "adamantium", mapOf(
            ArmorItem.Type.HELMET to 3,
            ArmorItem.Type.CHESTPLATE to 5,
            ArmorItem.Type.LEGGINGS to 4,
            ArmorItem.Type.BOOTS to 3
        ), 40, SoundEvents.ARMOR_EQUIP_NETHERITE, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_adamantium"))
    )

    // 锁链甲材质（银/远古金属/秘银/精金）— 防御值与板甲相同，但 assetName 指向锁链甲穿戴贴图
    private val SILVER_CHAINMAIL_MAT = createArmorMaterial(
        "silver_chainmail", mapOf(
            ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 3, ArmorItem.Type.LEGGINGS to 2, ArmorItem.Type.BOOTS to 1
        ), 30, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_silver"))
    )
    private val ANCIENT_METAL_CHAINMAIL_MAT = createArmorMaterial(
        "ancient_metal_chainmail", mapOf(
            ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 4, ArmorItem.Type.LEGGINGS to 3, ArmorItem.Type.BOOTS to 1
        ), 40, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_ancient_metal"))
    )
    private val MITHRIL_CHAINMAIL_MAT = createArmorMaterial(
        "mithril_chainmail", mapOf(
            ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 4, ArmorItem.Type.LEGGINGS to 3, ArmorItem.Type.BOOTS to 2
        ), 100, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_mithril"))
    )
    private val ADAMANTIUM_CHAINMAIL_MAT = createArmorMaterial(
        "adamantium_chainmail", mapOf(
            ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 5, ArmorItem.Type.LEGGINGS to 4, ArmorItem.Type.BOOTS to 3
        ), 40, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_adamantium"))
    )
    // 下界合金锁链甲：防御沿用艾德曼锁链甲；附魔值取 R196 EnumEquipmentMaterial netherite=15
    private val NETHERITE_CHAINMAIL_MAT = createArmorMaterial(
        "netherite_chainmail", mapOf(
            ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 5, ArmorItem.Type.LEGGINGS to 4, ArmorItem.Type.BOOTS to 3
        ), 15, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_netherite"))
    )

    // 锈铁护甲材质（R196 ItemArmor.getMaterialProtection: rusted_iron = 6；锁甲 −2 = 4）
    private val RUSTED_IRON_ARMOR_MAT = createArmorMaterial(
        "rusted_iron", mapOf(
            ArmorItem.Type.HELMET to 1,
            ArmorItem.Type.CHESTPLATE to 3,
            ArmorItem.Type.LEGGINGS to 2,
            ArmorItem.Type.BOOTS to 1
        ), 1, SoundEvents.ARMOR_EQUIP_IRON, 0.0f, 0.0f,   // R196 rusted_iron 附魔能力=0；1.21.11 Enchantable 要求 >0，取 1
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_iron"))
    )
    // 锁链锈铁：防御值与板甲相同（同 R196：仅 −2 protection），assetName 指向锁甲穿戴贴图
    private val RUSTED_IRON_CHAINMAIL_MAT = createArmorMaterial(
        "rusted_iron_chainmail", mapOf(
            ArmorItem.Type.HELMET to 1, ArmorItem.Type.CHESTPLATE to 3, ArmorItem.Type.LEGGINGS to 2, ArmorItem.Type.BOOTS to 1
        ), 1, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,   // R196 rusted_iron 附魔能力=0；1.21.11 Enchantable 要求 >0，取 1
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_iron"))
    )

    // ==================== R196 源文件数值表 ====================
    // 来自 EnumEquipmentMaterial.durability (R196 源)
    private const val FLINT_MAT_DUR = 1.0f
    private const val COPPER_MAT_DUR = 4.0f
    private const val GOLD_MAT_DUR = 4.0f
    private const val SILVER_MAT_DUR = 4.0f
    private const val IRON_MAT_DUR = 8.0f
    private const val ANCIENT_METAL_MAT_DUR = 16.0f
    private const val MITHRIL_MAT_DUR = 64.0f
    private const val ADAMANTIUM_MAT_DUR = 256.0f
    private const val NETHERITE_MAT_DUR = 512.0f
    private const val RUSTED_IRON_MAT_DUR = 4.0f

    // 来自 yj.getNumComponentsForDurability() 等 (R196 源)
    private const val PICKAXE_COMPONENTS = 3
    private const val AXE_COMPONENTS = 3
    private const val SHOVEL_COMPONENTS = 1
    private const val HOE_COMPONENTS = 2
    private const val SWORD_COMPONENTS = 2
    private const val HATCHET_COMPONENTS = 1
    private const val WAR_HAMMER_COMPONENTS = 5
    private const val BATTLE_AXE_COMPONENTS = 4
    private const val DAGGER_COMPONENTS = 1
    private const val KNIFE_COMPONENTS = 1
    private const val CUDGEL_COMPONENTS = 1
    private const val SCYTHE_COMPONENTS = 2
    private const val MATTOCK_COMPONENTS = 4
    private const val SHEARS_COMPONENTS = 2

    // 护甲部件数 (R196 源)
    private const val HELMET_COMPONENTS = 5
    private const val CHESTPLATE_COMPONENTS = 8
    private const val LEGGINGS_COMPONENTS = 7
    private const val BOOTS_COMPONENTS = 4
    private const val HORSE_COMPONENTS = 8

    /**
     * R196 源文件工具耐久公式: 4.0 × 部件数 × 材质耐久系数 × 100
     * 来源: xj.getMultipliedDurability()
     */
    private fun miteDurability(materialDurability: Float, components: Int): Int {
        return (4.0f * components * materialDurability * 100.0f).toInt()
    }

    /**
     * R196 源文件护甲耐久公式: 部件数 × 材质耐久系数 × 2
     * 锁甲不乘2（本mod暂无锁甲）
     */
    private fun miteArmorDurability(materialDurability: Float, components: Int): Int {
        return (components * materialDurability * 2).toInt()
    }

    /**
     * 创建带 id 的 Item.Properties
     */
    private fun makeProperties(name: String, maxStack: Int = 64): Item.Properties {
        // 1.21.1：无 REPAIRABLE 组件（1.21.2+ 才有），修复材料由 Tier.getRepairIngredient（工具）/
        // ArmorMaterial.repairIngredient（盔甲）接管；亦无 setId（注册走 Registry.register）。
        return Item.Properties().stacksTo(maxStack)
    }

    // ========== 燧石系物品 ==========
    @JvmField val FLINT_FRAGMENT: Item = register("flint_fragment", Item(makeProperties("flint_fragment", 64)))
    @JvmField val OBSIDIAN_SHARD: Item = register("obsidian_shard", Item(makeProperties("obsidian_shard", 64)))
    @JvmField val EMERALD_SHARD: Item = register("emerald_shard", Item(makeProperties("emerald_shard", 64)))
    @JvmField val DIAMOND_SHARD: Item = register("diamond_shard", Item(makeProperties("diamond_shard", 64)))
    // 注意：燧石碎片在本 mod 中已实现为 FLINT_FRAGMENT，不再另加 flint_shard
    @JvmField val GLASS_SHARD: Item = register("glass_shard", Item(makeProperties("glass_shard", 64)))
    @JvmField val QUARTZ_SHARD: Item = register("quartz_shard", Item(makeProperties("quartz_shard", 64)))
    @JvmField val LEATHER_CORD: Item = register("leather_cord", Item(makeProperties("leather_cord", 64)))

    // ========== 怪物掉落碎片（R196 Item.fragsInfernalCreeper 等） ==========
    // 地狱苦力怕掉落地狱碎片（见 InfernalCreeperEntity）
    @JvmField val INFERNAL_CREEPER_FRAG: Item = register("infernal_creeper_frag", Item(makeProperties("infernal_creeper_frag", 64)))

    // ========== 链条（ICPM R196 ItemChain：4 粒合成 1 链，链可拆回 4 粒） ==========
    @JvmField val COPPER_CHAIN: Item = register("copper_chain", Item(makeProperties("copper_chain", 64)))
    @JvmField val SILVER_CHAIN: Item = register("silver_chain", Item(makeProperties("silver_chain", 64)))
    @JvmField val GOLD_CHAIN: Item = register("gold_chain", Item(makeProperties("gold_chain", 64)))
    @JvmField val IRON_CHAIN: Item = register("iron_chain", Item(makeProperties("iron_chain", 64)))
    @JvmField val MITHRIL_CHAIN: Item = register("mithril_chain", Item(makeProperties("mithril_chain", 64)))
    @JvmField val ADAMANTIUM_CHAIN: Item = register("adamantium_chain", Item(makeProperties("adamantium_chain", 64)))
    @JvmField val ANCIENT_METAL_CHAIN: Item = register("ancient_metal_chain", Item(makeProperties("ancient_metal_chain", 64)))

    // ========== 钓鱼竿（ICPM R196 ItemFishingRod：2 木棍 + 线 + 碎片/粒，材料决定耐久） ==========
    // 用 ICPMFishingRodItem：清理可能残留的失效鱼钩引用，避免右键永远只能收线而无法抛竿
    @JvmField val FLINT_FISHING_ROD: Item = register("flint_fishing_rod", ICPMFishingRodItem(makeProperties("flint_fishing_rod", 1).durability(40)))
    @JvmField val OBSIDIAN_FISHING_ROD: Item = register("obsidian_fishing_rod", ICPMFishingRodItem(makeProperties("obsidian_fishing_rod", 1).durability(100)))
    @JvmField val COPPER_FISHING_ROD: Item = register("copper_fishing_rod", ICPMFishingRodItem(makeProperties("copper_fishing_rod", 1).durability(120)))
    @JvmField val SILVER_FISHING_ROD: Item = register("silver_fishing_rod", ICPMFishingRodItem(makeProperties("silver_fishing_rod", 1).durability(150)))
    @JvmField val GOLD_FISHING_ROD: Item = register("gold_fishing_rod", ICPMFishingRodItem(makeProperties("gold_fishing_rod", 1).durability(80)))
    @JvmField val IRON_FISHING_ROD: Item = register("iron_fishing_rod", ICPMFishingRodItem(makeProperties("iron_fishing_rod", 1).durability(200)))
    @JvmField val MITHRIL_FISHING_ROD: Item = register("mithril_fishing_rod", ICPMFishingRodItem(makeProperties("mithril_fishing_rod", 1).durability(400)))
    @JvmField val ADAMANTIUM_FISHING_ROD: Item = register("adamantium_fishing_rod", ICPMFishingRodItem(makeProperties("adamantium_fishing_rod", 1).durability(800)))
    @JvmField val ANCIENT_METAL_FISHING_ROD: Item = register("ancient_metal_fishing_rod", ICPMFishingRodItem(makeProperties("ancient_metal_fishing_rod", 1).durability(350)))

    // ========== 马铠 (ICPM 多级金属马铠) ==========
    // ⚠️ 初始化顺序铁律：HORSE_ARMOR_MATS 必须在下方马铠物品注册【之前】声明。
    // Kotlin object 的属性按源码顺序在 <clinit> 里初始化，晚声明会让 animalHorseArmor()
    // 对 null map 调 getValue → NPE（2026-10-17 实测：ICPMItems.<clinit> 崩，服务端起不来）。
    /** 马铠 material 表（金属 -> Holder），供 AnimalArmorItem 使用 */
    private val HORSE_ARMOR_MATS: Map<String, Holder<ArmorMaterial>> = listOf(
        "copper" to TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_copper")),
        "silver" to TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_silver")),
        "ancient_metal" to TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_ancient_metal")),
        "mithril" to TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_mithril")),
        "adamantium" to TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_adamantium"))
    ).associate { (metal, tag) -> metal to createHorseArmorMaterial(metal, tag) }

    // 1.21.1：马铠 = AnimalArmorItem(BODY 类型盔甲)。贴图经 BodyType.EQUESTRIAN locator 定位到
    // textures/entity/horse/armor/<material-key-path>.png（material key = icpm:<metal>_horse_armor）。

    @JvmField val COPPER_HORSE_ARMOR: Item = register("copper_horse_armor",
        animalHorseArmor("copper", makeProperties("copper_horse_armor", 1)
        .durability(miteArmorDurability(COPPER_MAT_DUR, HORSE_COMPONENTS))))
    @JvmField val SILVER_HORSE_ARMOR: Item = register("silver_horse_armor",
        animalHorseArmor("silver", makeProperties("silver_horse_armor", 1)
        .durability(miteArmorDurability(SILVER_MAT_DUR, HORSE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_HORSE_ARMOR: Item = register("ancient_metal_horse_armor",
        animalHorseArmor("ancient_metal", makeProperties("ancient_metal_horse_armor", 1)
        .durability(miteArmorDurability(ANCIENT_METAL_MAT_DUR, HORSE_COMPONENTS))))
    @JvmField val MITHRIL_HORSE_ARMOR: Item = register("mithril_horse_armor",
        animalHorseArmor("mithril", makeProperties("mithril_horse_armor", 1)
        .durability(miteArmorDurability(MITHRIL_MAT_DUR, HORSE_COMPONENTS))))
    @JvmField val ADAMANTIUM_HORSE_ARMOR: Item = register("adamantium_horse_armor",
        animalHorseArmor("adamantium", makeProperties("adamantium_horse_armor", 1)
        .durability(miteArmorDurability(ADAMANTIUM_MAT_DUR, HORSE_COMPONENTS))))

    // 燧石工具 (基于 R196 原版：仅铲子、短斧、斧子)
    @JvmField val FLINT_SHOVEL: Item = register("flint_shovel",
        ShovelItem(FLINT_TIER, makeProperties("flint_shovel", 1).attributes(DiggerItem.createAttributes(FLINT_TIER, 1f, -3.0f))
            .durability(miteDurability(FLINT_MAT_DUR, SHOVEL_COMPONENTS))))
    @JvmField val FLINT_HATCHET: Item = register("flint_hatchet",
        AxeItem(FLINT_TIER, makeProperties("flint_hatchet", 1).attributes(DiggerItem.createAttributes(FLINT_TIER, 2f, -3.2f))
            .durability(miteDurability(FLINT_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val FLINT_AXE: Item = register("flint_axe",
        AxeItem(FLINT_TIER, makeProperties("flint_axe", 1).attributes(DiggerItem.createAttributes(FLINT_TIER, 3f, -3.0f))
            .durability(miteDurability(FLINT_MAT_DUR, AXE_COMPONENTS))))

    // 小刀 (Knife) - R196 ItemKnife：getBaseDamageVsEntity() = 剑4 - 匕首2 - 小刀1 = 1.0
    // 总量 = 玩家基础1.0 + 基准1.0 + 燧石材质1.0 = 3.0，攻速 4.0
    @JvmField val FLINT_KNIFE: Item = register("flint_knife",
        SwordItem(FLINT_TIER, makeProperties("flint_knife", 1).attributes(SwordItem.createAttributes(FLINT_TIER, 1, 0.0f))
            .durability(miteDurability(FLINT_MAT_DUR, KNIFE_COMPONENTS))))

    // 黑曜石小刀 (Obsidian Knife) - R196 Material.obsidian 攻击加值 2.0，耐久 4×1×2.0×100 = 800
    // 总量 = 1.0 + 1.0 + 2.0 = 4.0（差值由 ICPMTechAttackMixin 在结算口补足）
    @JvmField val OBSIDIAN_KNIFE: Item = register("obsidian_knife",
        SwordItem(FLINT_TIER, makeProperties("obsidian_knife", 1).attributes(SwordItem.createAttributes(FLINT_TIER, 1, 0.0f))
            .durability(800)))

    // 矿石物品由 ICPM.java 的 registerAllBlocks() 自动创建，无需手动注册

    // ========== 铜系工具 ==========
    // 1.21.1 没有原版铜工具（铜系工具随 1.21.11 才加入原版）。
    // 按项目规则「低版本缺失且多处依赖的原版物品 → ICPM 自己按用法创建」，此处自行注册同名铜工具，
    // 供 ICPMToolProperties（已按 copper_pickaxe/axe/shovel/hoe 登记）与 ICPMToolRulesMixin 使用。
    @JvmField val COPPER_PICKAXE: Item = register("copper_pickaxe",
        PickaxeItem(COPPER_TIER, makeProperties("copper_pickaxe", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 1f, -2.8f))
            .durability(miteDurability(COPPER_MAT_DUR, PICKAXE_COMPONENTS))))
    @JvmField val COPPER_AXE: Item = register("copper_axe",
        AxeItem(COPPER_TIER, makeProperties("copper_axe", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 2f, -3.2f))
            .durability(miteDurability(COPPER_MAT_DUR, AXE_COMPONENTS))))
    @JvmField val COPPER_SHOVEL: Item = register("copper_shovel",
        ShovelItem(COPPER_TIER, makeProperties("copper_shovel", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 1f, -3.0f))
            .durability(miteDurability(COPPER_MAT_DUR, SHOVEL_COMPONENTS))))
    @JvmField val COPPER_HOE: Item = register("copper_hoe",
        HoeItem(COPPER_TIER, makeProperties("copper_hoe", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 1f, -2.0f))
            .durability(miteDurability(COPPER_MAT_DUR, HOE_COMPONENTS))))

    // ========== 铜制特殊工具 ==========
    @JvmField val COPPER_HATCHET: Item = register("copper_hatchet",
        AxeItem(COPPER_TIER, makeProperties("copper_hatchet", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 2f, -3.2f))
            .durability(miteDurability(COPPER_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val COPPER_DAGGER: Item = register("copper_dagger",
        SwordItem(COPPER_TIER, makeProperties("copper_dagger", 1).attributes(SwordItem.createAttributes(COPPER_TIER, 2, -1.8f))
            .durability(miteDurability(COPPER_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val COPPER_SCYTHE: Item = register("copper_scythe",
        HoeItem(COPPER_TIER, makeProperties("copper_scythe", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 1f, -2.0f))
            .durability(miteDurability(COPPER_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val WOOD_CUDGEL: Item = register("wood_cudgel", Item(makeProperties("wood_cudgel", 1)))
    @JvmField val COPPER_WAR_HAMMER: Item = register("copper_war_hammer",
        PickaxeItem(COPPER_TIER, makeProperties("copper_war_hammer", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 2f, -3.5f))
            .durability(miteDurability(COPPER_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val COPPER_BATTLE_AXE: Item = register("copper_battle_axe",
        AxeItem(COPPER_TIER, makeProperties("copper_battle_axe", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 4f, -3.2f))
            .durability(miteDurability(COPPER_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val COPPER_MATTOCK: Item = register("copper_mattock",
        ShovelItem(COPPER_TIER, makeProperties("copper_mattock", 1).attributes(DiggerItem.createAttributes(COPPER_TIER, 1f, -3.0f))
            .durability(miteDurability(COPPER_MAT_DUR, MATTOCK_COMPONENTS))))
    @JvmField val COPPER_SHEARS: Item = register("copper_shears",
        ShearsItem(makeProperties("copper_shears", 1)
            .durability(miteDurability(COPPER_MAT_DUR, SHEARS_COMPONENTS))))

    // ========== 金系工具 ==========
    // 原版 1.21.11 已有 golden_pickaxe/axe/shovel/hoe/sword 及金甲，ICPM 不再重复注册
    // 其 ICPM 属性（耐久/伤害）通过 VanillaToolDurabilityMixin + ICPMToolProperties 注入

    // ========== 金制特殊工具 ==========
    @JvmField val GOLD_HATCHET: Item = register("gold_hatchet",
        AxeItem(GOLD_TIER, makeProperties("gold_hatchet", 1).attributes(DiggerItem.createAttributes(GOLD_TIER, 2f, -3.2f))
            .durability(miteDurability(GOLD_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val GOLD_DAGGER: Item = register("gold_dagger",
        SwordItem(GOLD_TIER, makeProperties("gold_dagger", 1).attributes(SwordItem.createAttributes(GOLD_TIER, 2, -1.8f))
            .durability(miteDurability(GOLD_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val GOLD_SCYTHE: Item = register("gold_scythe",
        HoeItem(GOLD_TIER, makeProperties("gold_scythe", 1).attributes(DiggerItem.createAttributes(GOLD_TIER, 1f, -2.0f))
            .durability(miteDurability(GOLD_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val GOLD_WAR_HAMMER: Item = register("gold_war_hammer",
        PickaxeItem(GOLD_TIER, makeProperties("gold_war_hammer", 1).attributes(DiggerItem.createAttributes(GOLD_TIER, 2f, -3.5f))
            .durability(miteDurability(GOLD_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val GOLD_BATTLE_AXE: Item = register("gold_battle_axe",
        AxeItem(GOLD_TIER, makeProperties("gold_battle_axe", 1).attributes(DiggerItem.createAttributes(GOLD_TIER, 4f, -3.2f))
            .durability(miteDurability(GOLD_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val GOLD_MATTOCK: Item = register("gold_mattock",
        ShovelItem(GOLD_TIER, makeProperties("gold_mattock", 1).attributes(DiggerItem.createAttributes(GOLD_TIER, 1f, -3.0f))
            .durability(miteDurability(GOLD_MAT_DUR, MATTOCK_COMPONENTS))))
    @JvmField val GOLD_SHEARS: Item = register("gold_shears",
        ShearsItem(makeProperties("gold_shears", 1)
            .durability(miteDurability(GOLD_MAT_DUR, SHEARS_COMPONENTS))))

    // ========== 银系物品 ==========
    // 铜粒：1.21.2+ 原版才有 minecraft:copper_nugget，1.21.1 不存在，由 ICPM 自建以保证砧修复/僵尸掉落机制可用
    @JvmField val COPPER_NUGGET: Item = register("copper_nugget", Item(makeProperties("copper_nugget", 64)))
    @JvmField val SILVER_NUGGET: Item = register("silver_nugget", Item(makeProperties("silver_nugget", 64)))
    @JvmField val SILVER_INGOT: Item = register("silver_ingot", Item(makeProperties("silver_ingot", 64)))

    @JvmField val SILVER_SHOVEL: Item = register("silver_shovel",
        ShovelItem(SILVER_TIER, makeProperties("silver_shovel", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 1f, -3.0f))
            .durability(miteDurability(SILVER_MAT_DUR, SHOVEL_COMPONENTS))))
    @JvmField val SILVER_AXE: Item = register("silver_axe",
        AxeItem(SILVER_TIER, makeProperties("silver_axe", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 3f, -3.0f))
            .durability(miteDurability(SILVER_MAT_DUR, AXE_COMPONENTS))))
    @JvmField val SILVER_HOE: Item = register("silver_hoe",
        HoeItem(SILVER_TIER, makeProperties("silver_hoe", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 1f, -2.0f))
            .durability(miteDurability(SILVER_MAT_DUR, HOE_COMPONENTS))))
    @JvmField val SILVER_PICKAXE: Item = register("silver_pickaxe",
        PickaxeItem(SILVER_TIER, makeProperties("silver_pickaxe", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 2f, -2.8f))
            .durability(miteDurability(SILVER_MAT_DUR, PICKAXE_COMPONENTS))))
    @JvmField val SILVER_SWORD: Item = register("silver_sword",
        SwordItem(SILVER_TIER, makeProperties("silver_sword", 1).attributes(SwordItem.createAttributes(SILVER_TIER, 4, -2.4f))
            .durability(miteDurability(SILVER_MAT_DUR, SWORD_COMPONENTS))))

    // ========== 银制特殊工具 (R196 原版) ==========
    @JvmField val SILVER_HATCHET: Item = register("silver_hatchet",
        AxeItem(SILVER_TIER, makeProperties("silver_hatchet", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 2f, -3.2f))
            .durability(miteDurability(SILVER_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val SILVER_DAGGER: Item = register("silver_dagger",
        SwordItem(SILVER_TIER, makeProperties("silver_dagger", 1).attributes(SwordItem.createAttributes(SILVER_TIER, 2, -1.8f))
            .durability(miteDurability(SILVER_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val SILVER_WAR_HAMMER: Item = register("silver_war_hammer",
        PickaxeItem(SILVER_TIER, makeProperties("silver_war_hammer", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 2f, -3.5f))
            .durability(miteDurability(SILVER_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val SILVER_BATTLE_AXE: Item = register("silver_battle_axe",
        AxeItem(SILVER_TIER, makeProperties("silver_battle_axe", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 4f, -3.2f))
            .durability(miteDurability(SILVER_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val SILVER_SCYTHE: Item = register("silver_scythe",
        HoeItem(SILVER_TIER, makeProperties("silver_scythe", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 1f, -2.0f))
            .durability(miteDurability(SILVER_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val SILVER_MATTOCK: Item = register("silver_mattock",
        ShovelItem(SILVER_TIER, makeProperties("silver_mattock", 1).attributes(DiggerItem.createAttributes(SILVER_TIER, 1f, -3.0f))
            .durability(miteDurability(SILVER_MAT_DUR, MATTOCK_COMPONENTS))))
    @JvmField val SILVER_SHEARS: Item = register("silver_shears",
        ShearsItem(makeProperties("silver_shears", 1)
            .durability(miteDurability(SILVER_MAT_DUR, SHEARS_COMPONENTS))))

    // ========== 银制盔甲 (使用自定义材质，防御值基于 R196 源码) ==========
    // R196 银盔甲耐久: 部件数 × 材质耐久 × 2
    // 银材质系数 = 4.0: 头盔 5×4×2=40, 胸甲 8×4×2=64, 护腿 7×4×2=56, 靴子 4×4×2=32
    @JvmField val SILVER_HELMET: Item = register("silver_helmet",
        ArmorItem(SILVER_ARMOR_MAT, ArmorItem.Type.HELMET, makeProperties("silver_helmet", 1)
            .durability(miteArmorDurability(SILVER_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val SILVER_CHESTPLATE: Item = register("silver_chestplate",
        ArmorItem(SILVER_ARMOR_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("silver_chestplate", 1)
            .durability(miteArmorDurability(SILVER_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val SILVER_LEGGINGS: Item = register("silver_leggings",
        ArmorItem(SILVER_ARMOR_MAT, ArmorItem.Type.LEGGINGS, makeProperties("silver_leggings", 1)
            .durability(miteArmorDurability(SILVER_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val SILVER_BOOTS: Item = register("silver_boots",
        ArmorItem(SILVER_ARMOR_MAT, ArmorItem.Type.BOOTS, makeProperties("silver_boots", 1)
            .durability(miteArmorDurability(SILVER_MAT_DUR, BOOTS_COMPONENTS))))

    // ========== 远古金属系物品 ==========
    @JvmField val ANCIENT_METAL_NUGGET: Item = register("ancient_metal_nugget", Item(makeProperties("ancient_metal_nugget", 64)))
    @JvmField val ANCIENT_METAL_INGOT: Item = register("ancient_metal_ingot", Item(makeProperties("ancient_metal_ingot", 64)))

    // ========== 远古金属制盔甲 (使用自定义材质，防御值基于 R196 源码) ==========
    // R196 远古金属盔甲耐久: 部件数 × 材质耐久 × 2
    // 远古金属材质系数 = 16.0: 头盔 5×16×2=160, 胸甲 8×16×2=256, 护腿 7×16×2=224, 靴子 4×16×2=128
    @JvmField val ANCIENT_METAL_HELMET: Item = register("ancient_metal_helmet",
        ArmorItem(ANCIENT_METAL_ARMOR_MAT, ArmorItem.Type.HELMET, makeProperties("ancient_metal_helmet", 1)
            .durability(miteArmorDurability(ANCIENT_METAL_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val ANCIENT_METAL_CHESTPLATE: Item = register("ancient_metal_chestplate",
        ArmorItem(ANCIENT_METAL_ARMOR_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("ancient_metal_chestplate", 1)
            .durability(miteArmorDurability(ANCIENT_METAL_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_LEGGINGS: Item = register("ancient_metal_leggings",
        ArmorItem(ANCIENT_METAL_ARMOR_MAT, ArmorItem.Type.LEGGINGS, makeProperties("ancient_metal_leggings", 1)
            .durability(miteArmorDurability(ANCIENT_METAL_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val ANCIENT_METAL_BOOTS: Item = register("ancient_metal_boots",
        ArmorItem(ANCIENT_METAL_ARMOR_MAT, ArmorItem.Type.BOOTS, makeProperties("ancient_metal_boots", 1)
            .durability(miteArmorDurability(ANCIENT_METAL_MAT_DUR, BOOTS_COMPONENTS))))

    @JvmField val ANCIENT_METAL_SHOVEL: Item = register("ancient_metal_shovel",
        ShovelItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_shovel", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 1f, -3.0f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, SHOVEL_COMPONENTS))))
    @JvmField val ANCIENT_METAL_AXE: Item = register("ancient_metal_axe",
        AxeItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_axe", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 3f, -3.0f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, AXE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_HOE: Item = register("ancient_metal_hoe",
        HoeItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_hoe", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 1f, -2.0f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, HOE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_PICKAXE: Item = register("ancient_metal_pickaxe",
        PickaxeItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_pickaxe", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 2f, -2.8f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, PICKAXE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_SWORD: Item = register("ancient_metal_sword",
        SwordItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_sword", 1).attributes(SwordItem.createAttributes(ANCIENT_METAL_TIER, 4, -2.4f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, SWORD_COMPONENTS))))

    // ========== 远古金属特殊工具 (R196 原版) ==========
    @JvmField val ANCIENT_METAL_HATCHET: Item = register("ancient_metal_hatchet",
        AxeItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_hatchet", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 2f, -3.0f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val ANCIENT_METAL_DAGGER: Item = register("ancient_metal_dagger",
        SwordItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_dagger", 1).attributes(SwordItem.createAttributes(ANCIENT_METAL_TIER, 2, -1.8f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val ANCIENT_METAL_WAR_HAMMER: Item = register("ancient_metal_war_hammer",
        PickaxeItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_war_hammer", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 2f, -3.5f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val ANCIENT_METAL_BATTLE_AXE: Item = register("ancient_metal_battle_axe",
        AxeItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_battle_axe", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 4f, -3.2f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_SCYTHE: Item = register("ancient_metal_scythe",
        HoeItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_scythe", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 1f, -2.0f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_MATTOCK: Item = register("ancient_metal_mattock",
        ShovelItem(ANCIENT_METAL_TIER, makeProperties("ancient_metal_mattock", 1).attributes(DiggerItem.createAttributes(ANCIENT_METAL_TIER, 1f, -3.0f))
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, MATTOCK_COMPONENTS))))
    @JvmField val ANCIENT_METAL_SHEARS: Item = register("ancient_metal_shears",
        ShearsItem(makeProperties("ancient_metal_shears", 1)
            .durability(miteDurability(ANCIENT_METAL_MAT_DUR, SHEARS_COMPONENTS))))

    // ========== 秘银系物品 ==========
    @JvmField val MITHRIL_NUGGET: Item = register("mithril_nugget", Item(makeProperties("mithril_nugget", 64)))
    @JvmField val MITHRIL_INGOT: Item = register("mithril_ingot", Item(makeProperties("mithril_ingot", 64)))

    // ========== 秘银制盔甲 (使用自定义材质，防御值基于 R196 源码) ==========
    // R196 秘银盔甲耐久: 部件数 × 材质耐久 × 2
    // 秘银材质系数 = 64.0: 头盔 5×64×2=640, 胸甲 8×64×2=1024, 护腿 7×64×2=896, 靴子 4×64×2=512
    @JvmField val MITHRIL_HELMET: Item = register("mithril_helmet",
        ArmorItem(MITHRIL_ARMOR_MAT, ArmorItem.Type.HELMET, makeProperties("mithril_helmet", 1)
            .durability(miteArmorDurability(MITHRIL_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val MITHRIL_CHESTPLATE: Item = register("mithril_chestplate",
        ArmorItem(MITHRIL_ARMOR_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("mithril_chestplate", 1)
            .durability(miteArmorDurability(MITHRIL_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val MITHRIL_LEGGINGS: Item = register("mithril_leggings",
        ArmorItem(MITHRIL_ARMOR_MAT, ArmorItem.Type.LEGGINGS, makeProperties("mithril_leggings", 1)
            .durability(miteArmorDurability(MITHRIL_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val MITHRIL_BOOTS: Item = register("mithril_boots",
        ArmorItem(MITHRIL_ARMOR_MAT, ArmorItem.Type.BOOTS, makeProperties("mithril_boots", 1)
            .durability(miteArmorDurability(MITHRIL_MAT_DUR, BOOTS_COMPONENTS))))

    @JvmField val MITHRIL_SHOVEL: Item = register("mithril_shovel",
        ShovelItem(MITHRIL_TIER, makeProperties("mithril_shovel", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 1f, -3.0f))
            .durability(miteDurability(MITHRIL_MAT_DUR, SHOVEL_COMPONENTS))))
    @JvmField val MITHRIL_AXE: Item = register("mithril_axe",
        AxeItem(MITHRIL_TIER, makeProperties("mithril_axe", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 3f, -3.0f))
            .durability(miteDurability(MITHRIL_MAT_DUR, AXE_COMPONENTS))))
    @JvmField val MITHRIL_HOE: Item = register("mithril_hoe",
        HoeItem(MITHRIL_TIER, makeProperties("mithril_hoe", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 1f, -2.0f))
            .durability(miteDurability(MITHRIL_MAT_DUR, HOE_COMPONENTS))))
    @JvmField val MITHRIL_PICKAXE: Item = register("mithril_pickaxe",
        PickaxeItem(MITHRIL_TIER, makeProperties("mithril_pickaxe", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 2f, -2.8f))
            .durability(miteDurability(MITHRIL_MAT_DUR, PICKAXE_COMPONENTS))))
    @JvmField val MITHRIL_SWORD: Item = register("mithril_sword",
        SwordItem(MITHRIL_TIER, makeProperties("mithril_sword", 1).attributes(SwordItem.createAttributes(MITHRIL_TIER, 4, -2.4f))
            .durability(miteDurability(MITHRIL_MAT_DUR, SWORD_COMPONENTS))))

    // ========== 秘银特殊工具 (R196 原版) ==========
    @JvmField val MITHRIL_HATCHET: Item = register("mithril_hatchet",
        AxeItem(MITHRIL_TIER, makeProperties("mithril_hatchet", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 2f, -3.0f))
            .durability(miteDurability(MITHRIL_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val MITHRIL_DAGGER: Item = register("mithril_dagger",
        SwordItem(MITHRIL_TIER, makeProperties("mithril_dagger", 1).attributes(SwordItem.createAttributes(MITHRIL_TIER, 2, -1.8f))
            .durability(miteDurability(MITHRIL_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val MITHRIL_WAR_HAMMER: Item = register("mithril_war_hammer",
        PickaxeItem(MITHRIL_TIER, makeProperties("mithril_war_hammer", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 2f, -3.5f))
            .durability(miteDurability(MITHRIL_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val MITHRIL_BATTLE_AXE: Item = register("mithril_battle_axe",
        AxeItem(MITHRIL_TIER, makeProperties("mithril_battle_axe", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 4f, -3.2f))
            .durability(miteDurability(MITHRIL_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val MITHRIL_SCYTHE: Item = register("mithril_scythe",
        HoeItem(MITHRIL_TIER, makeProperties("mithril_scythe", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 1f, -2.0f))
            .durability(miteDurability(MITHRIL_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val MITHRIL_MATTOCK: Item = register("mithril_mattock",
        ShovelItem(MITHRIL_TIER, makeProperties("mithril_mattock", 1).attributes(DiggerItem.createAttributes(MITHRIL_TIER, 1f, -3.0f))
            .durability(miteDurability(MITHRIL_MAT_DUR, MATTOCK_COMPONENTS))))
    @JvmField val MITHRIL_SHEARS: Item = register("mithril_shears",
        ShearsItem(makeProperties("mithril_shears", 1)
            .durability(miteDurability(MITHRIL_MAT_DUR, SHEARS_COMPONENTS))))

    // ========== 艾德曼系物品 ==========
    @JvmField val ADAMANTIUM_NUGGET: Item = register("adamantium_nugget", Item(makeProperties("adamantium_nugget", 64)))
    @JvmField val ADAMANTIUM_INGOT: Item = register("adamantium_ingot", Item(makeProperties("adamantium_ingot", 64)))

    // ========== 艾德曼制盔甲 (使用自定义材质，防御值基于 R196 源码) ==========
    // R196 艾德曼盔甲耐久: 部件数 × 材质耐久 × 2
    // 艾德曼材质系数 = 256.0: 头盔 5×256×2=2560, 胸甲 8×256×2=4096, 护腿 7×256×2=3584, 靴子 4×256×2=2048
    @JvmField val ADAMANTIUM_HELMET: Item = register("adamantium_helmet",
        ArmorItem(ADAMANTIUM_ARMOR_MAT, ArmorItem.Type.HELMET, makeProperties("adamantium_helmet", 1)
            .durability(miteArmorDurability(ADAMANTIUM_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val ADAMANTIUM_CHESTPLATE: Item = register("adamantium_chestplate",
        ArmorItem(ADAMANTIUM_ARMOR_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("adamantium_chestplate", 1)
            .durability(miteArmorDurability(ADAMANTIUM_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val ADAMANTIUM_LEGGINGS: Item = register("adamantium_leggings",
        ArmorItem(ADAMANTIUM_ARMOR_MAT, ArmorItem.Type.LEGGINGS, makeProperties("adamantium_leggings", 1)
            .durability(miteArmorDurability(ADAMANTIUM_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val ADAMANTIUM_BOOTS: Item = register("adamantium_boots",
        ArmorItem(ADAMANTIUM_ARMOR_MAT, ArmorItem.Type.BOOTS, makeProperties("adamantium_boots", 1)
            .durability(miteArmorDurability(ADAMANTIUM_MAT_DUR, BOOTS_COMPONENTS))))

    @JvmField val ADAMANTIUM_SHOVEL: Item = register("adamantium_shovel",
        ShovelItem(ADAMANTIUM_TIER, makeProperties("adamantium_shovel", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 1f, -3.0f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, SHOVEL_COMPONENTS))))
    @JvmField val ADAMANTIUM_AXE: Item = register("adamantium_axe",
        AxeItem(ADAMANTIUM_TIER, makeProperties("adamantium_axe", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 3f, -3.0f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, AXE_COMPONENTS))))
    @JvmField val ADAMANTIUM_HOE: Item = register("adamantium_hoe",
        HoeItem(ADAMANTIUM_TIER, makeProperties("adamantium_hoe", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 1f, -2.0f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, HOE_COMPONENTS))))
    @JvmField val ADAMANTIUM_PICKAXE: Item = register("adamantium_pickaxe",
        PickaxeItem(ADAMANTIUM_TIER, makeProperties("adamantium_pickaxe", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 2f, -2.8f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, PICKAXE_COMPONENTS))))
    @JvmField val ADAMANTIUM_SWORD: Item = register("adamantium_sword",
        SwordItem(ADAMANTIUM_TIER, makeProperties("adamantium_sword", 1).attributes(SwordItem.createAttributes(ADAMANTIUM_TIER, 4, -2.4f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, SWORD_COMPONENTS))))

    // ========== 艾德曼特殊工具 (R196 原版) ==========
    @JvmField val ADAMANTIUM_HATCHET: Item = register("adamantium_hatchet",
        AxeItem(ADAMANTIUM_TIER, makeProperties("adamantium_hatchet", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 2f, -3.0f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val ADAMANTIUM_DAGGER: Item = register("adamantium_dagger",
        SwordItem(ADAMANTIUM_TIER, makeProperties("adamantium_dagger", 1).attributes(SwordItem.createAttributes(ADAMANTIUM_TIER, 2, -1.8f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val ADAMANTIUM_WAR_HAMMER: Item = register("adamantium_war_hammer",
        PickaxeItem(ADAMANTIUM_TIER, makeProperties("adamantium_war_hammer", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 2f, -3.5f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val ADAMANTIUM_BATTLE_AXE: Item = register("adamantium_battle_axe",
        AxeItem(ADAMANTIUM_TIER, makeProperties("adamantium_battle_axe", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 4f, -3.2f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val ADAMANTIUM_SCYTHE: Item = register("adamantium_scythe",
        HoeItem(ADAMANTIUM_TIER, makeProperties("adamantium_scythe", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 1f, -2.0f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val ADAMANTIUM_MATTOCK: Item = register("adamantium_mattock",
        ShovelItem(ADAMANTIUM_TIER, makeProperties("adamantium_mattock", 1).attributes(DiggerItem.createAttributes(ADAMANTIUM_TIER, 1f, -3.0f))
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, MATTOCK_COMPONENTS))))
    @JvmField val ADAMANTIUM_SHEARS: Item = register("adamantium_shears",
        ShearsItem(makeProperties("adamantium_shears", 1)
            .durability(miteDurability(ADAMANTIUM_MAT_DUR, SHEARS_COMPONENTS))))

    // ==================== 锈铁系物品（R196 Item.java:291-503，23 件） ====================
    // 伤害参数 x = R196 getBaseDamageVsEntity()；tier 补 Material.rusted_iron 的 +2.0
    @JvmField val RUSTED_IRON_PICKAXE: Item = register("rusted_iron_pickaxe",
        PickaxeItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_pickaxe", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 2f, -2.8f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, PICKAXE_COMPONENTS))))
    @JvmField val RUSTED_IRON_SHOVEL: Item = register("rusted_iron_shovel",
        ShovelItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_shovel", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 1f, -3.0f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, SHOVEL_COMPONENTS))))
    @JvmField val RUSTED_IRON_AXE: Item = register("rusted_iron_axe",
        AxeItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_axe", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 3f, -3.0f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, AXE_COMPONENTS))))
    @JvmField val RUSTED_IRON_HOE: Item = register("rusted_iron_hoe",
        HoeItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_hoe", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 1f, -2.0f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, HOE_COMPONENTS))))
    @JvmField val RUSTED_IRON_SWORD: Item = register("rusted_iron_sword",
        SwordItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_sword", 1).attributes(SwordItem.createAttributes(RUSTED_IRON_TIER, 4, -2.4f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, SWORD_COMPONENTS))))
    @JvmField val RUSTED_IRON_HATCHET: Item = register("rusted_iron_hatchet",
        AxeItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_hatchet", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 2f, -3.0f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val RUSTED_IRON_DAGGER: Item = register("rusted_iron_dagger",
        SwordItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_dagger", 1).attributes(SwordItem.createAttributes(RUSTED_IRON_TIER, 2, -1.8f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val RUSTED_IRON_KNIFE: Item = register("rusted_iron_knife",
        SwordItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_knife", 1).attributes(SwordItem.createAttributes(RUSTED_IRON_TIER, 1, 0.0f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, KNIFE_COMPONENTS))))
    @JvmField val RUSTED_IRON_WAR_HAMMER: Item = register("rusted_iron_war_hammer",
        PickaxeItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_war_hammer", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 2f, -3.5f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val RUSTED_IRON_BATTLE_AXE: Item = register("rusted_iron_battle_axe",
        AxeItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_battle_axe", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 4f, -3.2f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val RUSTED_IRON_SCYTHE: Item = register("rusted_iron_scythe",
        HoeItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_scythe", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 1f, -2.0f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val RUSTED_IRON_MATTOCK: Item = register("rusted_iron_mattock",
        ShovelItem(RUSTED_IRON_TIER, makeProperties("rusted_iron_mattock", 1).attributes(DiggerItem.createAttributes(RUSTED_IRON_TIER, 1f, -3.0f))
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, MATTOCK_COMPONENTS))))
    @JvmField val RUSTED_IRON_SHEARS: Item = register("rusted_iron_shears",
        ShearsItem(makeProperties("rusted_iron_shears", 1)
            .durability(miteDurability(RUSTED_IRON_MAT_DUR, SHEARS_COMPONENTS))))

    @JvmField val RUSTED_IRON_HELMET: Item = register("rusted_iron_helmet",
        ArmorItem(RUSTED_IRON_ARMOR_MAT, ArmorItem.Type.HELMET, makeProperties("rusted_iron_helmet", 1)
            .durability(miteArmorDurability(RUSTED_IRON_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val RUSTED_IRON_CHESTPLATE: Item = register("rusted_iron_chestplate",
        ArmorItem(RUSTED_IRON_ARMOR_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("rusted_iron_chestplate", 1)
            .durability(miteArmorDurability(RUSTED_IRON_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val RUSTED_IRON_LEGGINGS: Item = register("rusted_iron_leggings",
        ArmorItem(RUSTED_IRON_ARMOR_MAT, ArmorItem.Type.LEGGINGS, makeProperties("rusted_iron_leggings", 1)
            .durability(miteArmorDurability(RUSTED_IRON_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val RUSTED_IRON_BOOTS: Item = register("rusted_iron_boots",
        ArmorItem(RUSTED_IRON_ARMOR_MAT, ArmorItem.Type.BOOTS, makeProperties("rusted_iron_boots", 1)
            .durability(miteArmorDurability(RUSTED_IRON_MAT_DUR, BOOTS_COMPONENTS))))

    @JvmField val RUSTED_IRON_CHAINMAIL_HELMET: Item = register("rusted_iron_chainmail_helmet",
        ArmorItem(RUSTED_IRON_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("rusted_iron_chainmail_helmet", 1)
            .durability(chainmailDurability(RUSTED_IRON_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val RUSTED_IRON_CHAINMAIL_CHESTPLATE: Item = register("rusted_iron_chainmail_chestplate",
        ArmorItem(RUSTED_IRON_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("rusted_iron_chainmail_chestplate", 1)
            .durability(chainmailDurability(RUSTED_IRON_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val RUSTED_IRON_CHAINMAIL_LEGGINGS: Item = register("rusted_iron_chainmail_leggings",
        ArmorItem(RUSTED_IRON_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("rusted_iron_chainmail_leggings", 1)
            .durability(chainmailDurability(RUSTED_IRON_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val RUSTED_IRON_CHAINMAIL_BOOTS: Item = register("rusted_iron_chainmail_boots",
        ArmorItem(RUSTED_IRON_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("rusted_iron_chainmail_boots", 1)
            .durability(chainmailDurability(RUSTED_IRON_MAT_DUR, BOOTS_COMPONENTS))))

    // R196 ItemArrow.getMaterialDamageVsEntity() = 材质伤害 = 2；回收率沿用同档金(0.5)
    @JvmField val RUSTED_IRON_ARROW: Item = register("rusted_iron_arrow",
        ICPMArrowItem(2, 0.5f, makeProperties("rusted_iron_arrow", 64)))
    // R196 ItemChain
    @JvmField val RUSTED_IRON_CHAIN: Item = register("rusted_iron_chain", Item(makeProperties("rusted_iron_chain", 64)))


    // ========== 锁链甲 (R196 锁甲耐久 = 部件数 × 材质系数 × 1，不乘2) ==========
    // 7 种材质 × 头盔/胸甲/护腿/靴子 = 28 件
    // 防御值基于 R196 源码，与对应金属板甲一致（锁甲防御不衰减）
    private val COPPER_CHAINMAIL_MAT = createArmorMaterial(
        "copper_chainmail", mapOf(
            ArmorItem.Type.HELMET to 2,
            ArmorItem.Type.CHESTPLATE to 3,
            ArmorItem.Type.LEGGINGS to 2,
            ArmorItem.Type.BOOTS to 1
        ), 30, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_copper"))
    )
    private val GOLD_CHAINMAIL_MAT = createArmorMaterial(
        "gold_chainmail", mapOf(
            ArmorItem.Type.HELMET to 2,
            ArmorItem.Type.CHESTPLATE to 3,
            ArmorItem.Type.LEGGINGS to 2,
            ArmorItem.Type.BOOTS to 1
        ), 50, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_gold"))
    )
    private val IRON_CHAINMAIL_MAT = createArmorMaterial(
        "iron_chainmail", mapOf(
            ArmorItem.Type.HELMET to 2,
            ArmorItem.Type.CHESTPLATE to 4,
            ArmorItem.Type.LEGGINGS to 3,
            ArmorItem.Type.BOOTS to 1
        ), 30, SoundEvents.ARMOR_EQUIP_CHAIN, 0.0f, 0.0f,
        TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "repair_iron"))
    )

    private fun chainmailDurability(materialDurability: Float, components: Int): Int {
        return (components * materialDurability * 1).toInt()
    }

    // 铜锁链甲 (铜材质系数 4.0: 头盔 20, 胸甲 32, 护腿 28, 靴子 16)
    @JvmField val COPPER_CHAINMAIL_HELMET: Item = register("copper_chainmail_helmet",
        ArmorItem(COPPER_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("copper_chainmail_helmet", 1)
            .durability(chainmailDurability(COPPER_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val COPPER_CHAINMAIL_CHESTPLATE: Item = register("copper_chainmail_chestplate",
        ArmorItem(COPPER_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("copper_chainmail_chestplate", 1)
            .durability(chainmailDurability(COPPER_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val COPPER_CHAINMAIL_LEGGINGS: Item = register("copper_chainmail_leggings",
        ArmorItem(COPPER_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("copper_chainmail_leggings", 1)
            .durability(chainmailDurability(COPPER_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val COPPER_CHAINMAIL_BOOTS: Item = register("copper_chainmail_boots",
        ArmorItem(COPPER_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("copper_chainmail_boots", 1)
            .durability(chainmailDurability(COPPER_MAT_DUR, BOOTS_COMPONENTS))))

    // 金锁链甲 (金材质系数 4.0)
    @JvmField val GOLD_CHAINMAIL_HELMET: Item = register("gold_chainmail_helmet",
        ArmorItem(GOLD_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("gold_chainmail_helmet", 1)
            .durability(chainmailDurability(GOLD_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val GOLD_CHAINMAIL_CHESTPLATE: Item = register("gold_chainmail_chestplate",
        ArmorItem(GOLD_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("gold_chainmail_chestplate", 1)
            .durability(chainmailDurability(GOLD_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val GOLD_CHAINMAIL_LEGGINGS: Item = register("gold_chainmail_leggings",
        ArmorItem(GOLD_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("gold_chainmail_leggings", 1)
            .durability(chainmailDurability(GOLD_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val GOLD_CHAINMAIL_BOOTS: Item = register("gold_chainmail_boots",
        ArmorItem(GOLD_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("gold_chainmail_boots", 1)
            .durability(chainmailDurability(GOLD_MAT_DUR, BOOTS_COMPONENTS))))

    // 铁锁链甲 (铁材质系数 8.0: 头盔 40, 胸甲 64, 护腿 56, 靴子 32)
    @JvmField val IRON_CHAINMAIL_HELMET: Item = register("iron_chainmail_helmet",
        ArmorItem(IRON_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("iron_chainmail_helmet", 1)
            .durability(chainmailDurability(IRON_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val IRON_CHAINMAIL_CHESTPLATE: Item = register("iron_chainmail_chestplate",
        ArmorItem(IRON_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("iron_chainmail_chestplate", 1)
            .durability(chainmailDurability(IRON_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val IRON_CHAINMAIL_LEGGINGS: Item = register("iron_chainmail_leggings",
        ArmorItem(IRON_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("iron_chainmail_leggings", 1)
            .durability(chainmailDurability(IRON_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val IRON_CHAINMAIL_BOOTS: Item = register("iron_chainmail_boots",
        ArmorItem(IRON_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("iron_chainmail_boots", 1)
            .durability(chainmailDurability(IRON_MAT_DUR, BOOTS_COMPONENTS))))

    // 银锁链甲 (银材质系数 4.0)
    @JvmField val SILVER_CHAINMAIL_HELMET: Item = register("silver_chainmail_helmet",
        ArmorItem(SILVER_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("silver_chainmail_helmet", 1)
            .durability(chainmailDurability(SILVER_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val SILVER_CHAINMAIL_CHESTPLATE: Item = register("silver_chainmail_chestplate",
        ArmorItem(SILVER_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("silver_chainmail_chestplate", 1)
            .durability(chainmailDurability(SILVER_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val SILVER_CHAINMAIL_LEGGINGS: Item = register("silver_chainmail_leggings",
        ArmorItem(SILVER_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("silver_chainmail_leggings", 1)
            .durability(chainmailDurability(SILVER_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val SILVER_CHAINMAIL_BOOTS: Item = register("silver_chainmail_boots",
        ArmorItem(SILVER_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("silver_chainmail_boots", 1)
            .durability(chainmailDurability(SILVER_MAT_DUR, BOOTS_COMPONENTS))))

    // 远古金属锁链甲 (远古金属材质系数 16.0: 头盔 80, 胸甲 128, 护腿 112, 靴子 64)
    @JvmField val ANCIENT_METAL_CHAINMAIL_HELMET: Item = register("ancient_metal_chainmail_helmet",
        ArmorItem(ANCIENT_METAL_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("ancient_metal_chainmail_helmet", 1)
            .durability(chainmailDurability(ANCIENT_METAL_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val ANCIENT_METAL_CHAINMAIL_CHESTPLATE: Item = register("ancient_metal_chainmail_chestplate",
        ArmorItem(ANCIENT_METAL_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("ancient_metal_chainmail_chestplate", 1)
            .durability(chainmailDurability(ANCIENT_METAL_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val ANCIENT_METAL_CHAINMAIL_LEGGINGS: Item = register("ancient_metal_chainmail_leggings",
        ArmorItem(ANCIENT_METAL_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("ancient_metal_chainmail_leggings", 1)
            .durability(chainmailDurability(ANCIENT_METAL_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val ANCIENT_METAL_CHAINMAIL_BOOTS: Item = register("ancient_metal_chainmail_boots",
        ArmorItem(ANCIENT_METAL_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("ancient_metal_chainmail_boots", 1)
            .durability(chainmailDurability(ANCIENT_METAL_MAT_DUR, BOOTS_COMPONENTS))))

    // 秘银锁链甲 (秘银材质系数 64.0: 头盔 320, 胸甲 512, 护腿 448, 靴子 256)
    @JvmField val MITHRIL_CHAINMAIL_HELMET: Item = register("mithril_chainmail_helmet",
        ArmorItem(MITHRIL_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("mithril_chainmail_helmet", 1)
            .durability(chainmailDurability(MITHRIL_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val MITHRIL_CHAINMAIL_CHESTPLATE: Item = register("mithril_chainmail_chestplate",
        ArmorItem(MITHRIL_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("mithril_chainmail_chestplate", 1)
            .durability(chainmailDurability(MITHRIL_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val MITHRIL_CHAINMAIL_LEGGINGS: Item = register("mithril_chainmail_leggings",
        ArmorItem(MITHRIL_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("mithril_chainmail_leggings", 1)
            .durability(chainmailDurability(MITHRIL_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val MITHRIL_CHAINMAIL_BOOTS: Item = register("mithril_chainmail_boots",
        ArmorItem(MITHRIL_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("mithril_chainmail_boots", 1)
            .durability(chainmailDurability(MITHRIL_MAT_DUR, BOOTS_COMPONENTS))))

    // 艾德曼锁链甲 (艾德曼材质系数 256.0: 头盔 1280, 胸甲 2048, 护腿 1792, 靴子 1024)
    @JvmField val ADAMANTIUM_CHAINMAIL_HELMET: Item = register("adamantium_chainmail_helmet",
        ArmorItem(ADAMANTIUM_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("adamantium_chainmail_helmet", 1)
            .durability(chainmailDurability(ADAMANTIUM_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val ADAMANTIUM_CHAINMAIL_CHESTPLATE: Item = register("adamantium_chainmail_chestplate",
        ArmorItem(ADAMANTIUM_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("adamantium_chainmail_chestplate", 1)
            .durability(chainmailDurability(ADAMANTIUM_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val ADAMANTIUM_CHAINMAIL_LEGGINGS: Item = register("adamantium_chainmail_leggings",
        ArmorItem(ADAMANTIUM_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("adamantium_chainmail_leggings", 1)
            .durability(chainmailDurability(ADAMANTIUM_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val ADAMANTIUM_CHAINMAIL_BOOTS: Item = register("adamantium_chainmail_boots",
        ArmorItem(ADAMANTIUM_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("adamantium_chainmail_boots", 1)
            .durability(chainmailDurability(ADAMANTIUM_MAT_DUR, BOOTS_COMPONENTS))))

    // ========== 铁制特殊工具 (R196 铁: 耐久8.0, 附魔30, 伤害4.0) ==========
    // R196 iron: getDamageVsEntity() = 4.0f
    // 战锤伤害 = 稿子 + 1 = 5.0 + 1.0 = 6.0, 战斧伤害 = 剑 + 1 = 7.0 + 1.0 = 8.0
    @JvmField val IRON_HATCHET: Item = register("iron_hatchet",
        AxeItem(IRON_TIER, makeProperties("iron_hatchet", 1).attributes(DiggerItem.createAttributes(IRON_TIER, 2f, -3.2f))
            .durability(miteDurability(IRON_MAT_DUR, HATCHET_COMPONENTS))))
    @JvmField val IRON_DAGGER: Item = register("iron_dagger",
        SwordItem(IRON_TIER, makeProperties("iron_dagger", 1).attributes(SwordItem.createAttributes(IRON_TIER, 2, -1.8f))
            .durability(miteDurability(IRON_MAT_DUR, DAGGER_COMPONENTS))))
    @JvmField val IRON_WAR_HAMMER: Item = register("iron_war_hammer",
        PickaxeItem(IRON_TIER, makeProperties("iron_war_hammer", 1).attributes(DiggerItem.createAttributes(IRON_TIER, 2f, -3.5f))
            .durability(miteDurability(IRON_MAT_DUR, WAR_HAMMER_COMPONENTS))))
    @JvmField val IRON_BATTLE_AXE: Item = register("iron_battle_axe",
        AxeItem(IRON_TIER, makeProperties("iron_battle_axe", 1).attributes(DiggerItem.createAttributes(IRON_TIER, 4f, -3.2f))
            .durability(miteDurability(IRON_MAT_DUR, BATTLE_AXE_COMPONENTS))))
    @JvmField val IRON_SCYTHE: Item = register("iron_scythe",
        HoeItem(IRON_TIER, makeProperties("iron_scythe", 1).attributes(DiggerItem.createAttributes(IRON_TIER, 1f, -2.0f))
            .durability(miteDurability(IRON_MAT_DUR, SCYTHE_COMPONENTS))))
    @JvmField val IRON_MATTOCK: Item = register("iron_mattock",
        ShovelItem(IRON_TIER, makeProperties("iron_mattock", 1).attributes(DiggerItem.createAttributes(IRON_TIER, 1f, -3.0f))
            .durability(miteDurability(IRON_MAT_DUR, MATTOCK_COMPONENTS))))

    // ========== 下界合金特殊工具 (ICPM 扩展) ==========
    // 通过艾德曼工具 + 下界合金升级模板 + 下界合金锭 在锻造台升级获得
    // 耐久使用 NETHERITE_MAT_DUR = 256.0 (同艾德曼)

    // 匕首 (Dagger) - damage = 1.0 (sword 基础 1.0 + 材质 7.0 + P 1.0 = 9.0)
    @JvmField val NETHERITE_DAGGER: Item = register("netherite_dagger",
        SwordItem(NETHERITE_TIER, makeProperties("netherite_dagger", 1).attributes(SwordItem.createAttributes(NETHERITE_TIER, 2, -1.8f))
            .durability(miteDurability(NETHERITE_MAT_DUR, DAGGER_COMPONENTS))))

    // 短斧 (Hatchet) - damage = 材质 7.0 + P 1.0 = 8.0 (斧类 attackDamage = 1.0 附加)
    @JvmField val NETHERITE_HATCHET: Item = register("netherite_hatchet",
        AxeItem(NETHERITE_TIER, makeProperties("netherite_hatchet", 1).attributes(DiggerItem.createAttributes(NETHERITE_TIER, 2f, -3.0f))
            .durability(miteDurability(NETHERITE_MAT_DUR, HATCHET_COMPONENTS))))

    // 战锤 (WarHammer) - damage = 材质 7.0 + P 2.0 = 10.0 (镐类, 可挖石头)
    @JvmField val NETHERITE_WAR_HAMMER: Item = register("netherite_war_hammer",
        PickaxeItem(NETHERITE_TIER, makeProperties("netherite_war_hammer", 1).attributes(DiggerItem.createAttributes(NETHERITE_TIER, 2f, -3.5f))
            .durability(miteDurability(NETHERITE_MAT_DUR, WAR_HAMMER_COMPONENTS))))

    // 战斧 (BattleAxe) - damage = 材质 7.0 + P 4.0 = 12.0
    @JvmField val NETHERITE_BATTLE_AXE: Item = register("netherite_battle_axe",
        AxeItem(NETHERITE_TIER, makeProperties("netherite_battle_axe", 1).attributes(DiggerItem.createAttributes(NETHERITE_TIER, 4f, -3.2f))
            .durability(miteDurability(NETHERITE_MAT_DUR, BATTLE_AXE_COMPONENTS))))

    // 镰刀 (Scythe) - damage = 材质 7.0 + P 0.0 = 8.0
    @JvmField val NETHERITE_SCYTHE: Item = register("netherite_scythe",
        HoeItem(NETHERITE_TIER, makeProperties("netherite_scythe", 1).attributes(DiggerItem.createAttributes(NETHERITE_TIER, 1f, -2.0f))
            .durability(miteDurability(NETHERITE_MAT_DUR, SCYTHE_COMPONENTS))))

    // 鸭嘴锄 (Mattock) - damage = 材质 7.0 + P 1.0 = 9.0
    @JvmField val NETHERITE_MATTOCK: Item = register("netherite_mattock",
        ShovelItem(NETHERITE_TIER, makeProperties("netherite_mattock", 1).attributes(DiggerItem.createAttributes(NETHERITE_TIER, 1f, -3.0f))
            .durability(miteDurability(NETHERITE_MAT_DUR, MATTOCK_COMPONENTS))))

    // 下界合金长矛为原版 Minecraft 物品(minecraft:netherite_spear)，此处不重复注册。
    // 延续"艾德曼长矛 → 下界合金长矛"：通过锻造台升级配方(见 netherite_spear_from_adamantium.json)，
    // 将 ICPM 的 adamantium_spear 升级为原版 netherite_spear。

    // ========== 下界合金衍生制品 (ICPM 扩展，高版本新衍生物) ==========
    // 材料：粒 / 链条 / 币 / 箭 ；工具杂项：剪刀 / 钓鱼竿 / 弓 ；桶族：空/水/岩浆/牛奶/石头 ；护甲：锁链甲四件
    // 注：锭 / 块 / 镐锹斧锄剑 / 板甲 / 马铠 由原版 minecraft:netherite_* 提供，此处不重复注册。
    // 贴图由 adamantium 同件按「模板材质→下界合金」真实映射表换色生成。

    @JvmField val NETHERITE_NUGGET: Item = register("netherite_nugget", Item(makeProperties("netherite_nugget", 64)))
    @JvmField val NETHERITE_CHAIN: Item = register("netherite_chain", Item(makeProperties("netherite_chain", 64)))
    @JvmField val NETHERITE_COIN: Item = register("netherite_coin", Item(makeProperties("netherite_coin", 64)))
    @JvmField val NETHERITE_ARROW: Item = register("netherite_arrow",
        ICPMArrowItem(7, 0.9f, makeProperties("netherite_arrow", 64)))

    @JvmField val NETHERITE_SHEARS: Item = register("netherite_shears",
        ShearsItem(makeProperties("netherite_shears", 1)
            .durability(miteDurability(NETHERITE_MAT_DUR, SHEARS_COMPONENTS))))
    @JvmField val NETHERITE_FISHING_ROD: Item = register("netherite_fishing_rod",
        ICPMFishingRodItem(makeProperties("netherite_fishing_rod", 1).durability(1600)))
    @JvmField val NETHERITE_BOW: Item = register("netherite_bow",
        ICPMBowItem(1.4f, makeProperties("netherite_bow", 1).durability(256)))

    @JvmField val NETHERITE_BUCKET: Item = registerBucket("netherite_bucket", ICPMBucketItem(Fluids.EMPTY, "netherite", makeProperties("netherite_bucket", 1)))
    @JvmField val NETHERITE_WATER_BUCKET: Item = registerBucket("netherite_water_bucket", ICPMBucketItem(Fluids.WATER, "netherite", makeProperties("netherite_water_bucket", 1).craftRemainder(NETHERITE_BUCKET)))
    @JvmField val NETHERITE_LAVA_BUCKET: Item = registerBucket("netherite_lava_bucket", ICPMBucketItem(Fluids.LAVA, "netherite", makeProperties("netherite_lava_bucket", 1).craftRemainder(NETHERITE_BUCKET)))
    @JvmField val NETHERITE_MILK_BUCKET: Item = registerBucket("netherite_milk_bucket", ICPMMilkBucketItem("netherite", makeProperties("netherite_milk_bucket", 1).craftRemainder(NETHERITE_BUCKET)))
    @JvmField val NETHERITE_STONE_BUCKET: Item = registerBucket("netherite_stone_bucket", ICPMStoneBucketItem("netherite", makeProperties("netherite_stone_bucket", 1).craftRemainder(NETHERITE_BUCKET)))

    @JvmField val NETHERITE_CHAINMAIL_HELMET: Item = register("netherite_chainmail_helmet",
        ArmorItem(NETHERITE_CHAINMAIL_MAT, ArmorItem.Type.HELMET, makeProperties("netherite_chainmail_helmet", 1)
            .durability(chainmailDurability(NETHERITE_MAT_DUR, HELMET_COMPONENTS))))
    @JvmField val NETHERITE_CHAINMAIL_CHESTPLATE: Item = register("netherite_chainmail_chestplate",
        ArmorItem(NETHERITE_CHAINMAIL_MAT, ArmorItem.Type.CHESTPLATE, makeProperties("netherite_chainmail_chestplate", 1)
            .durability(chainmailDurability(NETHERITE_MAT_DUR, CHESTPLATE_COMPONENTS))))
    @JvmField val NETHERITE_CHAINMAIL_LEGGINGS: Item = register("netherite_chainmail_leggings",
        ArmorItem(NETHERITE_CHAINMAIL_MAT, ArmorItem.Type.LEGGINGS, makeProperties("netherite_chainmail_leggings", 1)
            .durability(chainmailDurability(NETHERITE_MAT_DUR, LEGGINGS_COMPONENTS))))
    @JvmField val NETHERITE_CHAINMAIL_BOOTS: Item = register("netherite_chainmail_boots",
        ArmorItem(NETHERITE_CHAINMAIL_MAT, ArmorItem.Type.BOOTS, makeProperties("netherite_chainmail_boots", 1)
            .durability(chainmailDurability(NETHERITE_MAT_DUR, BOOTS_COMPONENTS))))

    // ========== ICPM 特有食物 ==========
    // 数值基于 1.18.2-ICPM 移植(IFW)与 ICPM 1.6.4 合成表。
    // 原版已有的食物不在此注册，而是通过 ICPMFoodInjectionMixin 注入 ICPM 数值。
    // 注意：史莱姆球（slime_ball / slime_sphere）原版与本 mod 均已存在，绝不重复注册。
    @JvmField val FLOUR: Item = register("flour", Item(makeProperties("flour", 64))) // 面粉：不可直接食用，仅合成材料
    @JvmField val DOUGH: Item = register("dough", Item(makeProperties("dough", 64).food(ICPMFoodProperties.DOUGH)))
    @JvmField val CHEESE: Item = register("cheese", Item(makeProperties("cheese", 64).food(ICPMFoodProperties.CHEESE)))
    @JvmField val CHOCOLATE: Item = register("chocolate", Item(makeProperties("chocolate", 64).food(ICPMFoodProperties.CHOCOLATE)))
    @JvmField val ICE_CREAM: Item = register("ice_cream", Item(makeProperties("ice_cream", 4).food(ICPMFoodProperties.ICE_CREAM)))
    @JvmField val SORBET: Item = register("sorbet", Item(makeProperties("sorbet", 4).food(ICPMFoodProperties.SORBET)))
    @JvmField val MASHED_POTATO: Item = register("mashed_potato", Item(makeProperties("mashed_potato", 4).food(ICPMFoodProperties.MASHED_POTATO)))
    @JvmField val BEEF_STEW: Item = register("beef_stew", Item(makeProperties("beef_stew", 4).food(ICPMFoodProperties.BEEF_STEW)))
    @JvmField val CHICKEN_SOUP: Item = register("chicken_soup", Item(makeProperties("chicken_soup", 4).food(ICPMFoodProperties.CHICKEN_SOUP)))
    @JvmField val VEGETABLE_SOUP: Item = register("vegetable_soup", Item(makeProperties("vegetable_soup", 4).food(ICPMFoodProperties.VEGETABLE_SOUP)))
    @JvmField val VEGETABLE_SOUP_CREAM: Item = register("vegetable_soup_cream", Item(makeProperties("vegetable_soup_cream", 4).food(ICPMFoodProperties.VEGETABLE_SOUP_CREAM)))
    @JvmField val MUSHROOM_SOUP_CREAM: Item = register("mushroom_soup_cream", Item(makeProperties("mushroom_soup_cream", 4).food(ICPMFoodProperties.MUSHROOM_SOUP_CREAM)))
    @JvmField val PUMPKIN_SOUP: Item = register("pumpkin_soup", Item(makeProperties("pumpkin_soup", 4).food(ICPMFoodProperties.PUMPKIN_SOUP)))
    @JvmField val SALAD: Item = register("salad", Item(makeProperties("salad", 4).food(ICPMFoodProperties.SALAD)))
    @JvmField val PORRIDGE: Item = register("porridge", Item(makeProperties("porridge", 4).food(ICPMFoodProperties.PORRIDGE)))
    @JvmField val CEREAL: Item = register("cereal", Item(makeProperties("cereal", 4).food(ICPMFoodProperties.CEREAL)))
    @JvmField val ORANGE: Item = register("orange", Item(makeProperties("orange", 16).food(ICPMFoodProperties.ORANGE)))
    @JvmField val BANANA: Item = register("banana", Item(makeProperties("banana", 16).food(ICPMFoodProperties.BANANA)))
    @JvmField val BLUEBERRY: Item = register("blueberry", Item(makeProperties("blueberry", 16).food(ICPMFoodProperties.BLUEBERRY)))
    @JvmField val ONION: Item = register("onion", Item(makeProperties("onion", 16).food(ICPMFoodProperties.ONION)))
    @JvmField val WORM: Item = register("worm", IcpmWormItem(makeProperties("worm", 16).food(ICPMFoodProperties.WORM)))
    @JvmField val COOKED_WORM: Item = register("cooked_worm", Item(makeProperties("cooked_worm", 16).food(ICPMFoodProperties.COOKED_WORM)))
    @JvmField val MILK_BOWL: Item = register("milk_bowl", Item(makeProperties("milk_bowl", 4).food(ICPMFoodProperties.MILK_BOWL).craftRemainder(Items.BOWL)))
    @JvmField val WATER_BOWL: Item = register("water_bowl", Item(makeProperties("water_bowl", 4).food(ICPMFoodProperties.WATER_BOWL).craftRemainder(Items.BOWL)))

    // ========== 去咒药水（R196 ItemBottleOfDisenchanting：饮用解咒，豁免禁饮诅咒） ==========
    @JvmField val BOTTLE_OF_DISENCHANTING: Item = register("bottle_of_disenchanting", CurseCureItem(makeProperties("bottle_of_disenchanting", 1)))

    // ========== 粪便（ICPM 1.6.4 ItemManure：燃料 + 施肥） ==========
    @JvmField val MANURE: Item = register("manure", IcpmManureItem(makeProperties("manure", 64)))

    // ========== ICPM 特有材料物品 ==========
    // 宝石/矿石碎片
    @JvmField val RUBY: Item = register("ruby", Item(makeProperties("ruby", 64)))
    @JvmField val SAPPHIRE: Item = register("sapphire", Item(makeProperties("sapphire", 64)))
    @JvmField val PERIDOT: Item = register("peridot", Item(makeProperties("peridot", 64)))
    @JvmField val TOPAZ: Item = register("topaz", Item(makeProperties("topaz", 64)))
    @JvmField val AMETHYST: Item = register("amethyst", Item(makeProperties("amethyst", 64)))
    @JvmField val OPAL: Item = register("opal", Item(makeProperties("opal", 64)))

    // 矿石粒
    @JvmField val COPPER_ORE_CHUNK: Item = register("copper_ore_chunk", Item(makeProperties("copper_ore_chunk", 64)))
    @JvmField val TIN_ORE_CHUNK: Item = register("tin_ore_chunk", Item(makeProperties("tin_ore_chunk", 64)))
    @JvmField val LEAD_ORE_CHUNK: Item = register("lead_ore_chunk", Item(makeProperties("lead_ore_chunk", 64)))
    @JvmField val SILVER_ORE_CHUNK: Item = register("silver_ore_chunk", Item(makeProperties("silver_ore_chunk", 64)))
    @JvmField val GOLD_ORE_CHUNK: Item = register("gold_ore_chunk", Item(makeProperties("gold_ore_chunk", 64)))
    @JvmField val IRON_ORE_CHUNK: Item = register("iron_ore_chunk", Item(makeProperties("iron_ore_chunk", 64)))
    @JvmField val MITHRIL_ORE_CHUNK: Item = register("mithril_ore_chunk", Item(makeProperties("mithril_ore_chunk", 64)))
    @JvmField val ADAMANTIUM_ORE_CHUNK: Item = register("adamantium_ore_chunk", Item(makeProperties("adamantium_ore_chunk", 64)))

    // 金属锭/粒 (已有的保留，这里补充可能缺失的)
    @JvmField val TIN_INGOT: Item = register("tin_ingot", Item(makeProperties("tin_ingot", 64)))
    @JvmField val LEAD_INGOT: Item = register("lead_ingot", Item(makeProperties("lead_ingot", 64)))
    @JvmField val BRONZE_INGOT: Item = register("bronze_ingot", Item(makeProperties("bronze_ingot", 64)))
    @JvmField val STEEL_INGOT: Item = register("steel_ingot", Item(makeProperties("steel_ingot", 64)))

    // ========== 硬币 (ICPM 货币) ==========
    @JvmField val COPPER_COIN: Item = register("copper_coin", Item(makeProperties("copper_coin", 64)))
    @JvmField val SILVER_COIN: Item = register("silver_coin", Item(makeProperties("silver_coin", 64)))
    @JvmField val GOLD_COIN: Item = register("gold_coin", Item(makeProperties("gold_coin", 64)))
    @JvmField val ANCIENT_METAL_COIN: Item = register("ancient_metal_coin", Item(makeProperties("ancient_metal_coin", 64)))
    @JvmField val MITHRIL_COIN: Item = register("mithril_coin", Item(makeProperties("mithril_coin", 64)))
    @JvmField val ADAMANTIUM_COIN: Item = register("adamantium_coin", Item(makeProperties("adamantium_coin", 64)))

    // ========== 多级桶 (空/水/岩浆/牛奶/石头) ==========
    @JvmField val COPPER_BUCKET: Item = registerBucket("copper_bucket", ICPMBucketItem(Fluids.EMPTY, "copper", makeProperties("copper_bucket", 1)))
    @JvmField val COPPER_WATER_BUCKET: Item = registerBucket("copper_water_bucket", ICPMBucketItem(Fluids.WATER, "copper", makeProperties("copper_water_bucket", 1).craftRemainder(COPPER_BUCKET)))
    @JvmField val COPPER_LAVA_BUCKET: Item = registerBucket("copper_lava_bucket", ICPMBucketItem(Fluids.LAVA, "copper", makeProperties("copper_lava_bucket", 1).craftRemainder(COPPER_BUCKET)))
    @JvmField val COPPER_MILK_BUCKET: Item = registerBucket("copper_milk_bucket", ICPMMilkBucketItem("copper", makeProperties("copper_milk_bucket", 1).craftRemainder(COPPER_BUCKET)))
    @JvmField val COPPER_STONE_BUCKET: Item = registerBucket("copper_stone_bucket", ICPMStoneBucketItem("copper", makeProperties("copper_stone_bucket", 1).craftRemainder(COPPER_BUCKET)))

    @JvmField val SILVER_BUCKET: Item = registerBucket("silver_bucket", ICPMBucketItem(Fluids.EMPTY, "silver", makeProperties("silver_bucket", 1)))
    @JvmField val SILVER_WATER_BUCKET: Item = registerBucket("silver_water_bucket", ICPMBucketItem(Fluids.WATER, "silver", makeProperties("silver_water_bucket", 1).craftRemainder(SILVER_BUCKET)))
    @JvmField val SILVER_LAVA_BUCKET: Item = registerBucket("silver_lava_bucket", ICPMBucketItem(Fluids.LAVA, "silver", makeProperties("silver_lava_bucket", 1).craftRemainder(SILVER_BUCKET)))
    @JvmField val SILVER_MILK_BUCKET: Item = registerBucket("silver_milk_bucket", ICPMMilkBucketItem("silver", makeProperties("silver_milk_bucket", 1).craftRemainder(SILVER_BUCKET)))
    @JvmField val SILVER_STONE_BUCKET: Item = registerBucket("silver_stone_bucket", ICPMStoneBucketItem("silver", makeProperties("silver_stone_bucket", 1).craftRemainder(SILVER_BUCKET)))

    @JvmField val GOLD_BUCKET: Item = registerBucket("gold_bucket", ICPMBucketItem(Fluids.EMPTY, "gold", makeProperties("gold_bucket", 1)))
    @JvmField val GOLD_WATER_BUCKET: Item = registerBucket("gold_water_bucket", ICPMBucketItem(Fluids.WATER, "gold", makeProperties("gold_water_bucket", 1).craftRemainder(GOLD_BUCKET)))
    @JvmField val GOLD_LAVA_BUCKET: Item = registerBucket("gold_lava_bucket", ICPMBucketItem(Fluids.LAVA, "gold", makeProperties("gold_lava_bucket", 1).craftRemainder(GOLD_BUCKET)))
    @JvmField val GOLD_MILK_BUCKET: Item = registerBucket("gold_milk_bucket", ICPMMilkBucketItem("gold", makeProperties("gold_milk_bucket", 1).craftRemainder(GOLD_BUCKET)))
    @JvmField val GOLD_STONE_BUCKET: Item = registerBucket("gold_stone_bucket", ICPMStoneBucketItem("gold", makeProperties("gold_stone_bucket", 1).craftRemainder(GOLD_BUCKET)))

    // 铁桶已删除：原版 minecraft:bucket/water_bucket/lava_bucket/milk_bucket 即铁桶（行为一致），
    // 避免与原版重复注册。铁石桶语义同其它石桶（R196：岩浆桶遇水冷却产物，不可倒出，可工作台拆回空桶）；
    // 其 craftRemainder 返还"铁空桶"映射到原版 bucket（icpm:iron_bucket 已删除，emptyOf("iron") 需指向原版桶）。
    @JvmField val IRON_STONE_BUCKET: Item = registerBucket("iron_stone_bucket", ICPMStoneBucketItem("iron", makeProperties("iron_stone_bucket", 1).craftRemainder(net.minecraft.world.item.Items.BUCKET)))
    init {
        // 原版桶 = ICPM 铁桶族（R196 铁桶）；水/岩浆/奶桶一并登记以便 ICPMBuckets 索引与冷却转换
        name.icpm.item.ICPMBuckets.register("iron_bucket", net.minecraft.world.item.Items.BUCKET)
        name.icpm.item.ICPMBuckets.register("iron_water_bucket", net.minecraft.world.item.Items.WATER_BUCKET)
        name.icpm.item.ICPMBuckets.register("iron_lava_bucket", net.minecraft.world.item.Items.LAVA_BUCKET)
        name.icpm.item.ICPMBuckets.register("iron_milk_bucket", net.minecraft.world.item.Items.MILK_BUCKET)
    }

    @JvmField val ANCIENT_METAL_BUCKET: Item = registerBucket("ancient_metal_bucket", ICPMBucketItem(Fluids.EMPTY, "ancient_metal", makeProperties("ancient_metal_bucket", 1)))
    @JvmField val ANCIENT_METAL_WATER_BUCKET: Item = registerBucket("ancient_metal_water_bucket", ICPMBucketItem(Fluids.WATER, "ancient_metal", makeProperties("ancient_metal_water_bucket", 1).craftRemainder(ANCIENT_METAL_BUCKET)))
    @JvmField val ANCIENT_METAL_LAVA_BUCKET: Item = registerBucket("ancient_metal_lava_bucket", ICPMBucketItem(Fluids.LAVA, "ancient_metal", makeProperties("ancient_metal_lava_bucket", 1).craftRemainder(ANCIENT_METAL_BUCKET)))
    @JvmField val ANCIENT_METAL_MILK_BUCKET: Item = registerBucket("ancient_metal_milk_bucket", ICPMMilkBucketItem("ancient_metal", makeProperties("ancient_metal_milk_bucket", 1).craftRemainder(ANCIENT_METAL_BUCKET)))
    @JvmField val ANCIENT_METAL_STONE_BUCKET: Item = registerBucket("ancient_metal_stone_bucket", ICPMStoneBucketItem("ancient_metal", makeProperties("ancient_metal_stone_bucket", 1).craftRemainder(ANCIENT_METAL_BUCKET)))

    @JvmField val MITHRIL_BUCKET: Item = registerBucket("mithril_bucket", ICPMBucketItem(Fluids.EMPTY, "mithril", makeProperties("mithril_bucket", 1)))
    @JvmField val MITHRIL_WATER_BUCKET: Item = registerBucket("mithril_water_bucket", ICPMBucketItem(Fluids.WATER, "mithril", makeProperties("mithril_water_bucket", 1).craftRemainder(MITHRIL_BUCKET)))
    @JvmField val MITHRIL_LAVA_BUCKET: Item = registerBucket("mithril_lava_bucket", ICPMBucketItem(Fluids.LAVA, "mithril", makeProperties("mithril_lava_bucket", 1).craftRemainder(MITHRIL_BUCKET)))
    @JvmField val MITHRIL_MILK_BUCKET: Item = registerBucket("mithril_milk_bucket", ICPMMilkBucketItem("mithril", makeProperties("mithril_milk_bucket", 1).craftRemainder(MITHRIL_BUCKET)))
    @JvmField val MITHRIL_STONE_BUCKET: Item = registerBucket("mithril_stone_bucket", ICPMStoneBucketItem("mithril", makeProperties("mithril_stone_bucket", 1).craftRemainder(MITHRIL_BUCKET)))

    @JvmField val ADAMANTIUM_BUCKET: Item = registerBucket("adamantium_bucket", ICPMBucketItem(Fluids.EMPTY, "adamantium", makeProperties("adamantium_bucket", 1)))
    @JvmField val ADAMANTIUM_WATER_BUCKET: Item = registerBucket("adamantium_water_bucket", ICPMBucketItem(Fluids.WATER, "adamantium", makeProperties("adamantium_water_bucket", 1).craftRemainder(ADAMANTIUM_BUCKET)))
    @JvmField val ADAMANTIUM_LAVA_BUCKET: Item = registerBucket("adamantium_lava_bucket", ICPMBucketItem(Fluids.LAVA, "adamantium", makeProperties("adamantium_lava_bucket", 1).craftRemainder(ADAMANTIUM_BUCKET)))
    @JvmField val ADAMANTIUM_MILK_BUCKET: Item = registerBucket("adamantium_milk_bucket", ICPMMilkBucketItem("adamantium", makeProperties("adamantium_milk_bucket", 1).craftRemainder(ADAMANTIUM_BUCKET)))
    @JvmField val ADAMANTIUM_STONE_BUCKET: Item = registerBucket("adamantium_stone_bucket", ICPMStoneBucketItem("adamantium", makeProperties("adamantium_stone_bucket", 1).craftRemainder(ADAMANTIUM_BUCKET)))

    // ========== 其他杂项 ==========
    // 以下物品原版 1.21.11 已有，ICPM 不再重复注册，直接引用原版:
    // minecraft:feather, minecraft:leather, minecraft:string, minecraft:gunpowder,
    // minecraft:blaze_powder, minecraft:blaze_rod, minecraft:ender_pearl,
    // minecraft:ghast_tear, minecraft:magma_cream, minecraft:slime_ball,
    // minecraft:experience_bottle

    // ========== 箭矢 ==========
    // 数值来自 1.18.2-ICPM Items.java (damage, recoverChance):
    //   flint=1/0.3, obsidian=2/0.4, copper=3/0.6, silver=3/0.6, gold=2/0.5,
    //   iron=4/0.7, ancient_metal=4/0.8, mithril=5/0.8, adamantium=6/0.9
    // 用户确认阶段1排除 rusted_iron_arrow / tungsten_arrow（材料未实现）
    @JvmField val FLINT_ARROW: Item = register("flint_arrow",
        ICPMArrowItem(1, 0.3f, makeProperties("flint_arrow", 64)))
    @JvmField val OBSIDIAN_ARROW: Item = register("obsidian_arrow",
        ICPMArrowItem(2, 0.4f, makeProperties("obsidian_arrow", 64)))
    @JvmField val COPPER_ARROW: Item = register("copper_arrow",
        ICPMArrowItem(3, 0.6f, makeProperties("copper_arrow", 64)))
    @JvmField val SILVER_ARROW: Item = register("silver_arrow",
        ICPMArrowItem(3, 0.6f, makeProperties("silver_arrow", 64)))
    @JvmField val GOLD_ARROW: Item = register("gold_arrow",
        ICPMArrowItem(2, 0.5f, makeProperties("gold_arrow", 64)))
    @JvmField val IRON_ARROW: Item = register("iron_arrow",
        ICPMArrowItem(4, 0.7f, makeProperties("iron_arrow", 64)))
    @JvmField val ANCIENT_METAL_ARROW: Item = register("ancient_metal_arrow",
        ICPMArrowItem(4, 0.8f, makeProperties("ancient_metal_arrow", 64)))
    @JvmField val MITHRIL_ARROW: Item = register("mithril_arrow",
        ICPMArrowItem(5, 0.8f, makeProperties("mithril_arrow", 64)))
    @JvmField val ADAMANTIUM_ARROW: Item = register("adamantium_arrow",
        ICPMArrowItem(6, 0.9f, makeProperties("adamantium_arrow", 64)))

    // ========== 弓 ==========
    // 1.18.2-ICPM: bow(32耐久), ancient_metal_bow(64耐久, 速度x1.1), mithril_bow(128耐久, 速度x1.25)
    // R196 ItemBow 附魔 = 材质最高 enchantability：wood=10, ancient_metal=40, mithril=100
    @JvmField val BOW: Item = register("bow",
        BowItem(makeProperties("bow", 1).durability(32)))
    @JvmField val ANCIENT_METAL_BOW: Item = register("ancient_metal_bow",
        ICPMBowItem(1.1f, makeProperties("ancient_metal_bow", 1).durability(64)))
    @JvmField val MITHRIL_BOW: Item = register("mithril_bow",
        ICPMBowItem(1.25f, makeProperties("mithril_bow", 1).durability(128)))

    /**
     * 创建 ICPM 自定义护甲材质（1.21.1 ArmorMaterial record + ARMOR_MATERIAL 注册表）。
     * 与 1.21.11 的差异：1.21.2+ 的 ArmorMaterial 走 EquipmentAssets 数据化 asset；
     * 1.21.1 的贴图由 ArmorMaterial.Layer(ResourceLocation) 直接定位
     * textures/entity/<path>_layer_1/2.png（贴图已按该路径随包发布）。
     */
    private fun createArmorMaterial(
        name: String,
        defense: Map<ArmorItem.Type, Int>,
        enchantmentValue: Int,
        equipSound: Holder<SoundEvent>,
        toughness: Float,
        knockbackResistance: Float,
        repairIngredient: TagKey<Item>
    ): Holder<ArmorMaterial> {
        val id = ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, name)
        val layers = listOf(ArmorMaterial.Layer(id))
        val mat = ArmorMaterial(
            defense,
            enchantmentValue,
            equipSound,
            { Ingredient.of(repairIngredient) },
            layers,
            toughness,
            knockbackResistance
        )
        return Registry.registerForHolder(
            BuiltInRegistries.ARMOR_MATERIAL,
            ResourceKey.create(Registries.ARMOR_MATERIAL, id),
            mat
        )
    }

    /**
     * 马铠专用护甲材质（defense 为空：与 1.21.11 端一致——1.21.11 马铠为普通 Item + EQUIPPABLE，
     * 不提供 armor 值；此处只需承载修复材料与贴图 key）。
     * key = icpm:<metal>_horse_armor → 贴图 textures/entity/horse/armor/<metal>_horse_armor.png。
     */
    private fun createHorseArmorMaterial(metal: String, repairIngredient: TagKey<Item>): Holder<ArmorMaterial> {
        val id = ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, "${metal}_horse_armor")
        val mat = ArmorMaterial(
            emptyMap(),
            0,
            SoundEvents.ARMOR_EQUIP_IRON,
            { Ingredient.of(repairIngredient) },
            emptyList(),
            0.0f,
            0.0f
        )
        return Registry.registerForHolder(
            BuiltInRegistries.ARMOR_MATERIAL,
            ResourceKey.create(Registries.ARMOR_MATERIAL, id),
            mat
        )
    }

    /** 马铠注册辅助：AnimalArmorItem(BODY, EQUESTRIAN, 无 overlay) */
    private fun animalHorseArmor(metal: String, props: Item.Properties): AnimalArmorItem =
        AnimalArmorItem(
            HORSE_ARMOR_MATS.getValue(metal),
            AnimalArmorItem.BodyType.EQUESTRIAN,
            false,
            props
        )

    /**
     * 注册物品。
     *
     * 同时注册 mite: 命名空间别名：原 MITE 模组（及早期 ICPM 存档）的物品 ID 使用 mite: 前缀，
     * 而本模组改为 icpm: 前缀。旧存档里以 mite:* 存储的物品在读取时会被判为「未知类型」而跳过，
     * 进而触发玩家数据被打断/重新生成等问题。注册 mite: 别名后，旧档的 mite:* 物品可正常解析加载，
     * 重新保存时会被规范化回 icpm:*（同一 Item 实例，无数据丢失）。
     */
    private fun <T : Item> register(name: String, item: T): T {
        val id = ResourceLocation.fromNamespaceAndPath(ICPM.MOD_ID, name)
        val key = ResourceKey.create(Registries.ITEM, id)
        Registry.register(BuiltInRegistries.ITEM, key, item)
        return item
    }

    private fun <T : Item> registerBucket(name: String, item: T): T {
        val registered = register(name, item)
        ICPMBuckets.register(name, registered)
        return registered
    }

    fun init() {
        // 初始化时注册所有物品
    }
}
