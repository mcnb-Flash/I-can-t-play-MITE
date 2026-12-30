package name.icpm

import net.minecraft.resources.ResourceLocation
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.TagKey
import net.minecraft.world.food.FoodProperties
import net.minecraft.world.item.ArmorItem
import net.minecraft.world.item.ArmorMaterial
import net.minecraft.world.item.AxeItem
import net.minecraft.world.item.BowItem
import net.minecraft.world.item.HoeItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.PickaxeItem
import net.minecraft.world.item.ShearsItem
import net.minecraft.world.item.ShovelItem
import net.minecraft.world.item.SwordItem
import name.icpm.item.IcpmSpawnEggItem
import net.minecraft.world.item.Tier
import net.minecraft.world.item.Tiers
import net.minecraft.world.item.crafting.Ingredient
import net.minecraft.world.item.Items
import net.minecraftforge.registries.DeferredRegister
import net.minecraftforge.registries.ForgeRegistries
import net.minecraftforge.registries.RegistryObject
import name.icpm.entity.ICPMEntities
import name.icpm.item.GelatinousSphereItem
import name.icpm.item.ICPMArrowItem
import name.icpm.item.ICPMBowItem
import name.icpm.item.ICPMBucketItem
import name.icpm.item.ICPMMilkBucketItem
import name.icpm.item.ICPMStoneBucketItem
import name.icpm.item.ICPMFishingRodItem
import name.icpm.item.IcpmManureItem
import name.icpm.item.IcpmWormItem
import net.minecraft.world.level.material.Fluids

/**
 * ICPM · Forge 1.20.1 物品注册（DeferredRegister）。
 *
 * 数值严格基于 ICPM R196 反编译源（akc.getDamageVsEntity / xj.getBaseDamageVsEntity /
 * xj.getMultipliedDurability / EnumEquipmentMaterial），与 Fabric 1.21.1 端一致。
 *
 * 与 Fabric 的差异：
 *   - Fabric 1.21.1 用 `Registry.register` 急切注册；此处统一改 DeferredRegister，名称由注册键承载（icpm:<name>）。
 *   - Fabric 用 DataComponent 的 `.attributes(DiggerItem.createAttributes(...))` 设攻击/速度；1.20.1 用旧式构造器
 *     `(Tier, attackDamageBaseline, attackSpeed, Properties)`，ATTACK_DAMAGE 总量 = baseline + tier.attackDamageBonus。
 *   - 工具/护甲耐久：Fabric 由 mixin 动态计算；本端先用 R196 公式固定 `.durability(n)`（见 [name.icpm.common.ICPMDurability]）。
 */
object ICPMItems {
    val ITEMS: DeferredRegister<Item> = DeferredRegister.create(ForgeRegistries.ITEMS, ICPM.MOD_ID)

    private fun basic(name: String) =
        ITEMS.register(name) { Item(Item.Properties().stacksTo(64)) }

    // ============ 银 ============
    val SILVER_INGOT = basic("silver_ingot")
    val SILVER_NUGGET = basic("silver_nugget")

    // ============ 远古金属 ============
    val ANCIENT_METAL_INGOT = basic("ancient_metal_ingot")
    val ANCIENT_METAL_NUGGET = basic("ancient_metal_nugget")

    // ============ 秘银 ============
    val MITHRIL_INGOT = basic("mithril_ingot")
    val MITHRIL_NUGGET = basic("mithril_nugget")

    // ============ 艾德曼 ============
    val ADAMANTIUM_INGOT = basic("adamantium_ingot")
    val ADAMANTIUM_NUGGET = basic("adamantium_nugget")

    // ============ 下界合金（MITE 自定义粒；原版 1.20.1 无下界合金粒）============
    val NETHERITE_NUGGET = basic("netherite_nugget")

    // ============ 蓝莓（食物，饱食 2 / 饱和度 0.2）============
    val BLUEBERRY = ITEMS.register("blueberry") {
        Item(Item.Properties().stacksTo(64).food(FoodProperties.Builder().nutrition(2).saturationMod(0.2f).build()))
    }

    // ============ 铜粒（MITE 新增，原版铜无粒）============
    val COPPER_NUGGET = basic("copper_nugget")

    // ============ 币（货币系统，堆叠 64）============
    val COPPER_COIN = basic("copper_coin")
    val SILVER_COIN = basic("silver_coin")
    val GOLD_COIN = basic("gold_coin")
    val ANCIENT_METAL_COIN = basic("ancient_metal_coin")
    val MITHRIL_COIN = basic("mithril_coin")
    val ADAMANTIUM_COIN = basic("adamantium_coin")

    // =====================================================================
    // 工具
    // =====================================================================
    // 构造器助手（durability 取自 R196 公式 4 × 部件数 × 材质系数 × 100）。
    private fun pickaxe(name: String, dur: Int, tier: Tier, atk: Int, spd: Float): RegistryObject<Item> =
        ITEMS.register(name) { PickaxeItem(tier, atk, spd, Item.Properties().durability(dur)) }
    private fun axe(name: String, dur: Int, tier: Tier, atk: Int, spd: Float): RegistryObject<Item> =
        ITEMS.register(name) { AxeItem(tier, atk.toFloat(), spd, Item.Properties().durability(dur)) }
    private fun shovel(name: String, dur: Int, tier: Tier, atk: Int, spd: Float): RegistryObject<Item> =
        ITEMS.register(name) { ShovelItem(tier, atk.toFloat(), spd, Item.Properties().durability(dur)) }
    private fun hoe(name: String, dur: Int, tier: Tier, atk: Int, spd: Float): RegistryObject<Item> =
        ITEMS.register(name) { HoeItem(tier, atk, spd, Item.Properties().durability(dur)) }
    private fun sword(name: String, dur: Int, tier: Tier, atk: Int, spd: Float): RegistryObject<Item> =
        ITEMS.register(name) { SwordItem(tier, atk, spd, Item.Properties().durability(dur)) }

    // ---- 燧石系工具（R196 材质伤害 1.0，耐久系数 1.0）----
    // 耐久：knife/shovel/hatchet(1)=400，axe(3)=1200
    val FLINT_KNIFE = sword("flint_knife", 400, ICPMTiers.FLINT_TIER, 1, 0.0f)
    val FLINT_SHOVEL = shovel("flint_shovel", 400, ICPMTiers.FLINT_TIER, 1, -3.0f)
    val FLINT_HATCHET = axe("flint_hatchet", 400, ICPMTiers.FLINT_TIER, 2, -3.2f)
    val FLINT_AXE = axe("flint_axe", 1200, ICPMTiers.FLINT_TIER, 3, -3.0f)

    // ---- 银系工具（耐久系数 4.0）----
    // 耐久：shovel/hatchet/dagger(1)=1600，hoe/sword/scythe(2)=3200，pickaxe/axe(3)=4800，battle_axe/mattock(4)=6400，war_hammer(5)=8000
    val SILVER_PICKAXE = pickaxe("silver_pickaxe", 4800, ICPMTiers.SILVER_TIER, 2, -2.8f)
    val SILVER_AXE = axe("silver_axe", 4800, ICPMTiers.SILVER_TIER, 3, -3.0f)
    val SILVER_SHOVEL = shovel("silver_shovel", 1600, ICPMTiers.SILVER_TIER, 1, -3.0f)
    val SILVER_HOE = hoe("silver_hoe", 3200, ICPMTiers.SILVER_TIER, 1, -2.0f)
    val SILVER_SWORD = sword("silver_sword", 3200, ICPMTiers.SILVER_TIER, 4, -2.4f)
    val SILVER_HATCHET = axe("silver_hatchet", 1600, ICPMTiers.SILVER_TIER, 2, -3.2f)
    val SILVER_DAGGER = sword("silver_dagger", 1600, ICPMTiers.SILVER_TIER, 2, -1.8f)
    val SILVER_WAR_HAMMER = pickaxe("silver_war_hammer", 8000, ICPMTiers.SILVER_TIER, 2, -3.5f)
    val SILVER_BATTLE_AXE = axe("silver_battle_axe", 6400, ICPMTiers.SILVER_TIER, 4, -3.2f)
    val SILVER_SCYTHE = hoe("silver_scythe", 3200, ICPMTiers.SILVER_TIER, 1, -2.0f)
    val SILVER_MATTOCK = shovel("silver_mattock", 6400, ICPMTiers.SILVER_TIER, 1, -3.0f)

    // ---- 远古金属系工具（耐久系数 16.0）----
    val ANCIENT_METAL_PICKAXE = pickaxe("ancient_metal_pickaxe", 19200, ICPMTiers.ANCIENT_METAL_TIER, 2, -2.8f)
    val ANCIENT_METAL_AXE = axe("ancient_metal_axe", 19200, ICPMTiers.ANCIENT_METAL_TIER, 3, -3.0f)
    val ANCIENT_METAL_SHOVEL = shovel("ancient_metal_shovel", 6400, ICPMTiers.ANCIENT_METAL_TIER, 1, -3.0f)
    val ANCIENT_METAL_HOE = hoe("ancient_metal_hoe", 12800, ICPMTiers.ANCIENT_METAL_TIER, 1, -2.0f)
    val ANCIENT_METAL_SWORD = sword("ancient_metal_sword", 12800, ICPMTiers.ANCIENT_METAL_TIER, 4, -2.4f)
    val ANCIENT_METAL_HATCHET = axe("ancient_metal_hatchet", 6400, ICPMTiers.ANCIENT_METAL_TIER, 2, -3.2f)
    val ANCIENT_METAL_DAGGER = sword("ancient_metal_dagger", 6400, ICPMTiers.ANCIENT_METAL_TIER, 2, -1.8f)
    val ANCIENT_METAL_WAR_HAMMER = pickaxe("ancient_metal_war_hammer", 32000, ICPMTiers.ANCIENT_METAL_TIER, 2, -3.5f)
    val ANCIENT_METAL_BATTLE_AXE = axe("ancient_metal_battle_axe", 25600, ICPMTiers.ANCIENT_METAL_TIER, 4, -3.2f)
    val ANCIENT_METAL_SCYTHE = hoe("ancient_metal_scythe", 12800, ICPMTiers.ANCIENT_METAL_TIER, 1, -2.0f)
    val ANCIENT_METAL_MATTOCK = shovel("ancient_metal_mattock", 25600, ICPMTiers.ANCIENT_METAL_TIER, 1, -3.0f)

    // ---- 秘银系工具（耐久系数 64.0）----
    val MITHRIL_PICKAXE = pickaxe("mithril_pickaxe", 76800, ICPMTiers.MITHRIL_TIER, 2, -2.8f)
    val MITHRIL_AXE = axe("mithril_axe", 76800, ICPMTiers.MITHRIL_TIER, 3, -3.0f)
    val MITHRIL_SHOVEL = shovel("mithril_shovel", 25600, ICPMTiers.MITHRIL_TIER, 1, -3.0f)
    val MITHRIL_HOE = hoe("mithril_hoe", 51200, ICPMTiers.MITHRIL_TIER, 1, -2.0f)
    val MITHRIL_SWORD = sword("mithril_sword", 51200, ICPMTiers.MITHRIL_TIER, 4, -2.4f)
    val MITHRIL_HATCHET = axe("mithril_hatchet", 25600, ICPMTiers.MITHRIL_TIER, 2, -3.2f)
    val MITHRIL_DAGGER = sword("mithril_dagger", 25600, ICPMTiers.MITHRIL_TIER, 2, -1.8f)
    val MITHRIL_WAR_HAMMER = pickaxe("mithril_war_hammer", 128000, ICPMTiers.MITHRIL_TIER, 2, -3.5f)
    val MITHRIL_BATTLE_AXE = axe("mithril_battle_axe", 102400, ICPMTiers.MITHRIL_TIER, 4, -3.2f)
    val MITHRIL_SCYTHE = hoe("mithril_scythe", 51200, ICPMTiers.MITHRIL_TIER, 1, -2.0f)
    val MITHRIL_MATTOCK = shovel("mithril_mattock", 102400, ICPMTiers.MITHRIL_TIER, 1, -3.0f)

    // ---- 艾德曼系工具（耐久系数 256.0）----
    val ADAMANTIUM_PICKAXE = pickaxe("adamantium_pickaxe", 307200, ICPMTiers.ADAMANTIUM_TIER, 2, -2.8f)
    val ADAMANTIUM_AXE = axe("adamantium_axe", 307200, ICPMTiers.ADAMANTIUM_TIER, 3, -3.0f)
    val ADAMANTIUM_SHOVEL = shovel("adamantium_shovel", 102400, ICPMTiers.ADAMANTIUM_TIER, 1, -3.0f)
    val ADAMANTIUM_HOE = hoe("adamantium_hoe", 204800, ICPMTiers.ADAMANTIUM_TIER, 1, -2.0f)
    val ADAMANTIUM_SWORD = sword("adamantium_sword", 204800, ICPMTiers.ADAMANTIUM_TIER, 4, -2.4f)
    val ADAMANTIUM_HATCHET = axe("adamantium_hatchet", 102400, ICPMTiers.ADAMANTIUM_TIER, 2, -3.2f)
    val ADAMANTIUM_DAGGER = sword("adamantium_dagger", 102400, ICPMTiers.ADAMANTIUM_TIER, 2, -1.8f)
    val ADAMANTIUM_WAR_HAMMER = pickaxe("adamantium_war_hammer", 512000, ICPMTiers.ADAMANTIUM_TIER, 2, -3.5f)
    val ADAMANTIUM_BATTLE_AXE = axe("adamantium_battle_axe", 409600, ICPMTiers.ADAMANTIUM_TIER, 4, -3.2f)
    val ADAMANTIUM_SCYTHE = hoe("adamantium_scythe", 204800, ICPMTiers.ADAMANTIUM_TIER, 1, -2.0f)
    val ADAMANTIUM_MATTOCK = shovel("adamantium_mattock", 409600, ICPMTiers.ADAMANTIUM_TIER, 1, -3.0f)

    // =====================================================================
    // 护甲（板甲）
    // 防御值 / 附魔值 / 装备音效严格来自 Fabric 端 createArmorMaterial 调用；
    // 耐久 = 部件数 × 材质系数 × 2（R196 公式）。
    // =====================================================================
    /** 通用护甲材质实现（1.20.1 [ArmorMaterial] 接口）。 */
    class IcpmArmorMaterial(
        private val matName: String,
        private val durability: Map<ArmorItem.Type, Int>,
        private val defense: Map<ArmorItem.Type, Int>,
        private val enchant: Int,
        private val equipSound: net.minecraft.sounds.SoundEvent,
        private val toughness: Float,
        private val knockback: Float,
        private val repair: Ingredient
    ) : ArmorMaterial {
        override fun getDurabilityForType(type: ArmorItem.Type): Int = durability.getValue(type)
        override fun getDefenseForType(type: ArmorItem.Type): Int = defense.getValue(type)
        override fun getEnchantmentValue(): Int = enchant
        override fun getEquipSound(): net.minecraft.sounds.SoundEvent = equipSound
        override fun getRepairIngredient(): Ingredient = repair
        override fun getName(): String = matName
        override fun getToughness(): Float = toughness
        override fun getKnockbackResistance(): Float = knockback
    }

    private fun repairOf(tag: String): Ingredient =
        Ingredient.of(TagKey.create(net.minecraft.core.registries.Registries.ITEM, ResourceLocation(ICPM.MOD_ID, tag)))

    private fun armorMat(
        name: String, dur: Map<ArmorItem.Type, Int>, def: Map<ArmorItem.Type, Int>,
        ench: Int, sound: net.minecraft.sounds.SoundEvent, tag: String
    ): IcpmArmorMaterial = IcpmArmorMaterial(name, dur, def, ench, sound, 0.0f, 0.0f, repairOf(tag))

    private fun armor(name: String, mat: ArmorMaterial, type: ArmorItem.Type): RegistryObject<Item> =
        ITEMS.register(name) { ArmorItem(mat, type, Item.Properties()) }

    private val SILVER_ARMOR = armorMat(
        "silver",
        mapOf(ArmorItem.Type.HELMET to 40, ArmorItem.Type.CHESTPLATE to 64, ArmorItem.Type.LEGGINGS to 56, ArmorItem.Type.BOOTS to 32),
        mapOf(ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 3, ArmorItem.Type.LEGGINGS to 2, ArmorItem.Type.BOOTS to 1),
        30, SoundEvents.ARMOR_EQUIP_GOLD, "repair_silver"
    )
    private val ANCIENT_METAL_ARMOR = armorMat(
        "ancient_metal",
        mapOf(ArmorItem.Type.HELMET to 160, ArmorItem.Type.CHESTPLATE to 256, ArmorItem.Type.LEGGINGS to 224, ArmorItem.Type.BOOTS to 128),
        mapOf(ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 4, ArmorItem.Type.LEGGINGS to 3, ArmorItem.Type.BOOTS to 1),
        40, SoundEvents.ARMOR_EQUIP_IRON, "repair_ancient_metal"
    )
    private val MITHRIL_ARMOR = armorMat(
        "mithril",
        mapOf(ArmorItem.Type.HELMET to 640, ArmorItem.Type.CHESTPLATE to 1024, ArmorItem.Type.LEGGINGS to 896, ArmorItem.Type.BOOTS to 512),
        mapOf(ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 4, ArmorItem.Type.LEGGINGS to 3, ArmorItem.Type.BOOTS to 2),
        100, SoundEvents.ARMOR_EQUIP_DIAMOND, "repair_mithril"
    )
    private val ADAMANTIUM_ARMOR = armorMat(
        "adamantium",
        mapOf(ArmorItem.Type.HELMET to 2560, ArmorItem.Type.CHESTPLATE to 4096, ArmorItem.Type.LEGGINGS to 3584, ArmorItem.Type.BOOTS to 2048),
        mapOf(ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 5, ArmorItem.Type.LEGGINGS to 4, ArmorItem.Type.BOOTS to 3),
        40, SoundEvents.ARMOR_EQUIP_NETHERITE, "repair_adamantium"
    )

    val SILVER_HELMET = armor("silver_helmet", SILVER_ARMOR, ArmorItem.Type.HELMET)
    val SILVER_CHESTPLATE = armor("silver_chestplate", SILVER_ARMOR, ArmorItem.Type.CHESTPLATE)
    val SILVER_LEGGINGS = armor("silver_leggings", SILVER_ARMOR, ArmorItem.Type.LEGGINGS)
    val SILVER_BOOTS = armor("silver_boots", SILVER_ARMOR, ArmorItem.Type.BOOTS)

    val ANCIENT_METAL_HELMET = armor("ancient_metal_helmet", ANCIENT_METAL_ARMOR, ArmorItem.Type.HELMET)
    val ANCIENT_METAL_CHESTPLATE = armor("ancient_metal_chestplate", ANCIENT_METAL_ARMOR, ArmorItem.Type.CHESTPLATE)
    val ANCIENT_METAL_LEGGINGS = armor("ancient_metal_leggings", ANCIENT_METAL_ARMOR, ArmorItem.Type.LEGGINGS)
    val ANCIENT_METAL_BOOTS = armor("ancient_metal_boots", ANCIENT_METAL_ARMOR, ArmorItem.Type.BOOTS)

    val MITHRIL_HELMET = armor("mithril_helmet", MITHRIL_ARMOR, ArmorItem.Type.HELMET)
    val MITHRIL_CHESTPLATE = armor("mithril_chestplate", MITHRIL_ARMOR, ArmorItem.Type.CHESTPLATE)
    val MITHRIL_LEGGINGS = armor("mithril_leggings", MITHRIL_ARMOR, ArmorItem.Type.LEGGINGS)
    val MITHRIL_BOOTS = armor("mithril_boots", MITHRIL_ARMOR, ArmorItem.Type.BOOTS)

    val ADAMANTIUM_HELMET = armor("adamantium_helmet", ADAMANTIUM_ARMOR, ArmorItem.Type.HELMET)
    val ADAMANTIUM_CHESTPLATE = armor("adamantium_chestplate", ADAMANTIUM_ARMOR, ArmorItem.Type.CHESTPLATE)
    val ADAMANTIUM_LEGGINGS = armor("adamantium_leggings", ADAMANTIUM_ARMOR, ArmorItem.Type.LEGGINGS)
    val ADAMANTIUM_BOOTS = armor("adamantium_boots", ADAMANTIUM_ARMOR, ArmorItem.Type.BOOTS)

    // =====================================================================
    // 锁链甲（MITE 金属锁链；防御值与板甲相同档，assetName 指向锁链贴图）
    // 耐久 = 部件数 × 材质系数（R196 chainmailDurability）；铜/银/金系数 4.0、铁 8.0、远古金属 16.0
    // =====================================================================
    private val COPPER_CHAINMAIL_ARMOR = armorMat(
        "copper_chainmail",
        mapOf(ArmorItem.Type.HELMET to 20, ArmorItem.Type.CHESTPLATE to 32, ArmorItem.Type.LEGGINGS to 28, ArmorItem.Type.BOOTS to 16),
        mapOf(ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 3, ArmorItem.Type.LEGGINGS to 2, ArmorItem.Type.BOOTS to 1),
        30, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_copper"
    )
    private val GOLD_CHAINMAIL_ARMOR = armorMat(
        "gold_chainmail",
        mapOf(ArmorItem.Type.HELMET to 20, ArmorItem.Type.CHESTPLATE to 32, ArmorItem.Type.LEGGINGS to 28, ArmorItem.Type.BOOTS to 16),
        mapOf(ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 3, ArmorItem.Type.LEGGINGS to 2, ArmorItem.Type.BOOTS to 1),
        50, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_gold"
    )
    private val IRON_CHAINMAIL_ARMOR = armorMat(
        "iron_chainmail",
        mapOf(ArmorItem.Type.HELMET to 40, ArmorItem.Type.CHESTPLATE to 64, ArmorItem.Type.LEGGINGS to 56, ArmorItem.Type.BOOTS to 32),
        mapOf(ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 4, ArmorItem.Type.LEGGINGS to 3, ArmorItem.Type.BOOTS to 1),
        30, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_iron"
    )
    private val SILVER_CHAINMAIL_ARMOR = armorMat(
        "silver_chainmail",
        mapOf(ArmorItem.Type.HELMET to 20, ArmorItem.Type.CHESTPLATE to 32, ArmorItem.Type.LEGGINGS to 28, ArmorItem.Type.BOOTS to 16),
        mapOf(ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 3, ArmorItem.Type.LEGGINGS to 2, ArmorItem.Type.BOOTS to 1),
        30, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_silver"
    )
    private val ANCIENT_METAL_CHAINMAIL_ARMOR = armorMat(
        "ancient_metal_chainmail",
        mapOf(ArmorItem.Type.HELMET to 80, ArmorItem.Type.CHESTPLATE to 128, ArmorItem.Type.LEGGINGS to 112, ArmorItem.Type.BOOTS to 64),
        mapOf(ArmorItem.Type.HELMET to 2, ArmorItem.Type.CHESTPLATE to 4, ArmorItem.Type.LEGGINGS to 3, ArmorItem.Type.BOOTS to 1),
        40, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_ancient_metal"
    )

    val COPPER_CHAINMAIL_HELMET = armor("copper_chainmail_helmet", COPPER_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET)
    val COPPER_CHAINMAIL_CHESTPLATE = armor("copper_chainmail_chestplate", COPPER_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE)
    val COPPER_CHAINMAIL_LEGGINGS = armor("copper_chainmail_leggings", COPPER_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS)
    val COPPER_CHAINMAIL_BOOTS = armor("copper_chainmail_boots", COPPER_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS)

    val GOLD_CHAINMAIL_HELMET = armor("gold_chainmail_helmet", GOLD_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET)
    val GOLD_CHAINMAIL_CHESTPLATE = armor("gold_chainmail_chestplate", GOLD_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE)
    val GOLD_CHAINMAIL_LEGGINGS = armor("gold_chainmail_leggings", GOLD_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS)
    val GOLD_CHAINMAIL_BOOTS = armor("gold_chainmail_boots", GOLD_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS)

    val IRON_CHAINMAIL_HELMET = armor("iron_chainmail_helmet", IRON_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET)
    val IRON_CHAINMAIL_CHESTPLATE = armor("iron_chainmail_chestplate", IRON_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE)
    val IRON_CHAINMAIL_LEGGINGS = armor("iron_chainmail_leggings", IRON_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS)
    val IRON_CHAINMAIL_BOOTS = armor("iron_chainmail_boots", IRON_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS)

    val SILVER_CHAINMAIL_HELMET = armor("silver_chainmail_helmet", SILVER_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET)
    val SILVER_CHAINMAIL_CHESTPLATE = armor("silver_chainmail_chestplate", SILVER_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE)
    val SILVER_CHAINMAIL_LEGGINGS = armor("silver_chainmail_leggings", SILVER_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS)
    val SILVER_CHAINMAIL_BOOTS = armor("silver_chainmail_boots", SILVER_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS)

    val ANCIENT_METAL_CHAINMAIL_HELMET = armor("ancient_metal_chainmail_helmet", ANCIENT_METAL_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET)
    val ANCIENT_METAL_CHAINMAIL_CHESTPLATE = armor("ancient_metal_chainmail_chestplate", ANCIENT_METAL_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE)
    val ANCIENT_METAL_CHAINMAIL_LEGGINGS = armor("ancient_metal_chainmail_leggings", ANCIENT_METAL_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS)
    val ANCIENT_METAL_CHAINMAIL_BOOTS = armor("ancient_metal_chainmail_boots", ANCIENT_METAL_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS)

    // ---- 铁战锤（R196 ItemWarHammer 继承镐；atk 2 / spd -3.5；耐久 4×5×8×100=16000）----
    val IRON_WAR_HAMMER = pickaxe("iron_war_hammer", 16000, Tiers.IRON, 2, -3.5f)

    // ---- 锈铁系（R196 rusted_iron：材质伤害 2.0 / 耐久系数 4.0 / 采掘等级 2）----
    val RUSTED_IRON_SWORD = sword("rusted_iron_sword", 3200, ICPMTiers.RUSTED_IRON_TIER, 4, -2.4f)
    val RUSTED_IRON_BATTLE_AXE = axe("rusted_iron_battle_axe", 6400, ICPMTiers.RUSTED_IRON_TIER, 4, -3.2f)
    val RUSTED_IRON_WAR_HAMMER = pickaxe("rusted_iron_war_hammer", 8000, ICPMTiers.RUSTED_IRON_TIER, 2, -3.5f)

    // 锈铁板甲（R196 ItemArmor rusted_iron 防护 1/3/2/1；附魔 0 取 1；耐久 = 部件×4.0×2）
    private val RUSTED_IRON_ARMOR = armorMat(
        "rusted_iron",
        mapOf(ArmorItem.Type.HELMET to 20, ArmorItem.Type.CHESTPLATE to 32, ArmorItem.Type.LEGGINGS to 28, ArmorItem.Type.BOOTS to 16),
        mapOf(ArmorItem.Type.HELMET to 1, ArmorItem.Type.CHESTPLATE to 3, ArmorItem.Type.LEGGINGS to 2, ArmorItem.Type.BOOTS to 1),
        1, SoundEvents.ARMOR_EQUIP_IRON, "repair_iron"
    )

    val RUSTED_IRON_HELMET = armor("rusted_iron_helmet", RUSTED_IRON_ARMOR, ArmorItem.Type.HELMET)
    val RUSTED_IRON_CHESTPLATE = armor("rusted_iron_chestplate", RUSTED_IRON_ARMOR, ArmorItem.Type.CHESTPLATE)
    val RUSTED_IRON_LEGGINGS = armor("rusted_iron_leggings", RUSTED_IRON_ARMOR, ArmorItem.Type.LEGGINGS)
    val RUSTED_IRON_BOOTS = armor("rusted_iron_boots", RUSTED_IRON_ARMOR, ArmorItem.Type.BOOTS)

    // ---- 地狱苦力怕碎片（R196 fragsInfernalCreeper）----
    val INFERNAL_CREEPER_FRAG = basic("infernal_creeper_frag")

    // =====================================================================
    // 弓 / 箭 / 钓鱼竿 / 食物 / 粪便 / 凝胶球 / 生成蛋
    // =====================================================================

    // ---- 弓（velocityMultiplier, durability）----
    val BOW = ITEMS.register("bow") { BowItem(Item.Properties().durability(32)) }
    val ANCIENT_METAL_BOW = ITEMS.register("ancient_metal_bow") { ICPMBowItem(1.1f, Item.Properties().durability(64)) }
    val MITHRIL_BOW = ITEMS.register("mithril_bow") { ICPMBowItem(1.25f, Item.Properties().durability(128)) }
    val NETHERITE_BOW = ITEMS.register("netherite_bow") { ICPMBowItem(1.4f, Item.Properties().durability(256)) }

    // ---- 箭（damage, recoverChance）----
    private fun icpmArrow(name: String, damage: Int, recoverChance: Float): RegistryObject<Item> =
        ITEMS.register(name) { ICPMArrowItem(damage, recoverChance, Item.Properties().stacksTo(64)) }

    val FLINT_ARROW = icpmArrow("flint_arrow", 1, 0.3f)
    val OBSIDIAN_ARROW = icpmArrow("obsidian_arrow", 2, 0.4f)
    val COPPER_ARROW = icpmArrow("copper_arrow", 3, 0.6f)
    val SILVER_ARROW = icpmArrow("silver_arrow", 3, 0.6f)
    val GOLD_ARROW = icpmArrow("gold_arrow", 2, 0.5f)
    val IRON_ARROW = icpmArrow("iron_arrow", 4, 0.7f)
    val ANCIENT_METAL_ARROW = icpmArrow("ancient_metal_arrow", 4, 0.8f)
    val MITHRIL_ARROW = icpmArrow("mithril_arrow", 5, 0.8f)
    val ADAMANTIUM_ARROW = icpmArrow("adamantium_arrow", 6, 0.9f)
    val RUSTED_IRON_ARROW = icpmArrow("rusted_iron_arrow", 2, 0.5f)
    val NETHERITE_ARROW = icpmArrow("netherite_arrow", 7, 0.9f)

    // ---- 钓鱼竿（durability）----
    private fun fishingRod(name: String, dur: Int): RegistryObject<Item> =
        ITEMS.register(name) { ICPMFishingRodItem(Item.Properties().durability(dur)) }

    val FLINT_FISHING_ROD = fishingRod("flint_fishing_rod", 40)
    val OBSIDIAN_FISHING_ROD = fishingRod("obsidian_fishing_rod", 100)
    val COPPER_FISHING_ROD = fishingRod("copper_fishing_rod", 120)
    val SILVER_FISHING_ROD = fishingRod("silver_fishing_rod", 150)
    val GOLD_FISHING_ROD = fishingRod("gold_fishing_rod", 80)
    val IRON_FISHING_ROD = fishingRod("iron_fishing_rod", 200)
    val MITHRIL_FISHING_ROD = fishingRod("mithril_fishing_rod", 400)
    val ADAMANTIUM_FISHING_ROD = fishingRod("adamantium_fishing_rod", 800)
    val ANCIENT_METAL_FISHING_ROD = fishingRod("ancient_metal_fishing_rod", 350)
    val NETHERITE_FISHING_ROD = fishingRod("netherite_fishing_rod", 1600)

    // ---- 食物（WORM / COOKED_WORM / MILK_BOWL / WATER_BOWL）----
    // 注：ICPM 自定义饱食度系统（satiation/nutrition）将在 mixin 阶段接入；
    // 此处先给原版 FoodProperties 保证可食用。
    val WORM = ITEMS.register("worm") {
        IcpmWormItem(Item.Properties().stacksTo(16).food(FoodProperties.Builder().nutrition(1).saturationMod(0.1f).build()))
    }
    val COOKED_WORM = ITEMS.register("cooked_worm") {
        Item(Item.Properties().stacksTo(16).food(FoodProperties.Builder().nutrition(3).saturationMod(0.4f).build()))
    }
    val MILK_BOWL = ITEMS.register("milk_bowl") {
        Item(Item.Properties().stacksTo(4).food(FoodProperties.Builder().nutrition(2).saturationMod(0.3f).build()).craftRemainder(Items.BOWL))
    }
    val WATER_BOWL = ITEMS.register("water_bowl") {
        Item(Item.Properties().stacksTo(4).food(FoodProperties.Builder().nutrition(1).saturationMod(0.1f).build()).craftRemainder(Items.BOWL))
    }

    // ---- 粪便 ----
    val MANURE = ITEMS.register("manure") { IcpmManureItem(Item.Properties().stacksTo(64)) }

    // ---- 凝胶球（subtype, attackDamage, projectilePower）----
    private fun gelSphere(name: String, subtype: Int, atk: Float, power: Float): RegistryObject<Item> =
        ITEMS.register(name) { GelatinousSphereItem(Item.Properties().stacksTo(16), subtype, atk, power) }

    val SLIME_SPHERE = gelSphere("slime_sphere", 0, 1.0f, 1.5f)
    val OCHRE_JELLY = gelSphere("ochre_jelly", 1, 2.0f, 1.6f)
    val CRIMSON_BLOB = gelSphere("crimson_blob", 2, 3.0f, 1.7f)
    val GEL_OOZE = gelSphere("ooze", 3, 3.0f, 1.7f)
    val PUDDING_SPHERE = gelSphere("pudding", 4, 4.0f, 1.8f)

    // ---- 凝胶生成蛋（懒解析：规避 ITEM 注册早于 ENTITY 导致的 RegistryObject.get() 空指针）----
    val JELLY_SPAWN_EGG = ITEMS.register("jelly_spawn_egg") {
        IcpmSpawnEggItem(ResourceLocation("icpm", "jelly"), 0x7CFC00, 0x4C9900, Item.Properties().stacksTo(64))
    }
    val BLOB_SPAWN_EGG = ITEMS.register("blob_spawn_egg") {
        IcpmSpawnEggItem(ResourceLocation("icpm", "blob"), 0xCC2222, 0x880000, Item.Properties().stacksTo(64))
    }
    val OOZE_SPAWN_EGG = ITEMS.register("ooze_spawn_egg") {
        IcpmSpawnEggItem(ResourceLocation("icpm", "ooze"), 0x9932CC, 0x5A1A7A, Item.Properties().stacksTo(64))
    }
    val PUDDING_SPAWN_EGG = ITEMS.register("pudding_spawn_egg") {
        IcpmSpawnEggItem(ResourceLocation("icpm", "pudding"), 0xE8D8A0, 0xC0A060, Item.Properties().stacksTo(64))
    }

    // ============ 多级桶（R196 水源·桶；7 金属 × 空/水/岩浆/奶/石）============
    // 铁桶族由原版 minecraft:bucket/water_bucket/lava_bucket 代表（行为一致），此处仅补铁石桶。
    // craftRemainder 指向本金属空桶：DeferredRegister 惰性创建，empty.get() 在 supplier 运行时才求值，
    // 且空桶先于满桶注册，故引用到的是同一实例。
    private fun bucketProps(remainder: Item?): Item.Properties {
        val p = Item.Properties().stacksTo(1)
        return if (remainder != null) p.craftRemainder(remainder) else p
    }

    private fun registerMetalBuckets(metal: String) {
        val empty = ITEMS.register("${metal}_bucket") {
            ICPMBucketItem(Fluids.EMPTY, metal, Item.Properties().stacksTo(1))
        }
        ITEMS.register("${metal}_water_bucket") {
            ICPMBucketItem(Fluids.WATER, metal, bucketProps(empty.get()))
        }
        ITEMS.register("${metal}_lava_bucket") {
            ICPMBucketItem(Fluids.LAVA, metal, bucketProps(empty.get()))
        }
        ITEMS.register("${metal}_milk_bucket") {
            ICPMMilkBucketItem(metal, bucketProps(empty.get()))
        }
        ITEMS.register("${metal}_stone_bucket") {
            ICPMStoneBucketItem(metal, bucketProps(empty.get()))
        }
    }

    val IRON_STONE_BUCKET = ITEMS.register("iron_stone_bucket") {
        ICPMStoneBucketItem("iron", Item.Properties().stacksTo(1).craftRemainder(Items.BUCKET))
    }

    init {
        registerMetalBuckets("copper")
        registerMetalBuckets("silver")
        registerMetalBuckets("gold")
        registerMetalBuckets("ancient_metal")
        registerMetalBuckets("mithril")
        registerMetalBuckets("adamantium")
        registerMetalBuckets("netherite")
    }

    // =====================================================================
    // 补注：配方引用但早期批次漏注册的物品（2026-12-25 移植后错误点审计）
    //
    // 这些物品在 1.20.1 的模型/贴图/lang/配方均已齐备，唯独本文件缺注册，
    // 导致对应配方加载失败或产出空气。注册名与数值严格对照 Fabric 1.21.1
    // `name.icpm.item.ICPMItems`，耐久按 R196 公式：
    //   miteDurability = 4 × 部件数 × 材质系数 × 100
    //   chainmailDurability = 部件数 × 材质系数
    // 材质系数：copper/gold/silver=4, ancient_metal=16, mithril=64,
    //           adamantium=256, netherite=512。
    // =====================================================================

    private fun miteDur(matDur: Float, components: Int): Int =
        (4.0f * components * matDur * 100.0f).toInt()

    private fun chainDur(matDur: Float, components: Int): Int =
        (components * matDur).toInt()

    // ---- 碎片 / 绳 / 币 ----
    val FLINT_FRAGMENT = basic("flint_fragment")
    val OBSIDIAN_SHARD = basic("obsidian_shard")
    val EMERALD_SHARD = basic("emerald_shard")
    val DIAMOND_SHARD = basic("diamond_shard")
    val QUARTZ_SHARD = basic("quartz_shard")
    val LEATHER_CORD = basic("leather_cord")
    val NETHERITE_COIN = basic("netherite_coin")

    // ---- 金属链（铜/银/金/铁/秘银/艾德曼/远古金属/下界合金）----
    val COPPER_CHAIN = basic("copper_chain")
    val SILVER_CHAIN = basic("silver_chain")
    val GOLD_CHAIN = basic("gold_chain")
    val IRON_CHAIN = basic("iron_chain")
    val MITHRIL_CHAIN = basic("mithril_chain")
    val ADAMANTIUM_CHAIN = basic("adamantium_chain")
    val ANCIENT_METAL_CHAIN = basic("ancient_metal_chain")
    val NETHERITE_CHAIN = basic("netherite_chain")

    // ---- 金属剪 ----
    private fun shears(name: String, matDur: Float): RegistryObject<Item> =
        ITEMS.register(name) { ShearsItem(Item.Properties().stacksTo(1).durability(miteDur(matDur, 2))) }

    val COPPER_SHEARS = shears("copper_shears", 4.0f)
    val GOLD_SHEARS = shears("gold_shears", 4.0f)
    val SILVER_SHEARS = shears("silver_shears", 4.0f)
    val ANCIENT_METAL_SHEARS = shears("ancient_metal_shears", 16.0f)
    val MITHRIL_SHEARS = shears("mithril_shears", 64.0f)
    val ADAMANTIUM_SHEARS = shears("adamantium_shears", 256.0f)
    val NETHERITE_SHEARS = shears("netherite_shears", 512.0f)

    // ---- 锁甲（秘银 / 艾德曼 / 下界合金）----
    private val MITHRIL_CHAINMAIL_ARMOR = armorMat(
        "mithril_chainmail",
        mapOf(ArmorItem.Type.HELMET to 320, ArmorItem.Type.CHESTPLATE to 512, ArmorItem.Type.LEGGINGS to 448, ArmorItem.Type.BOOTS to 256),
        mapOf(ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 4, ArmorItem.Type.LEGGINGS to 3, ArmorItem.Type.BOOTS to 2),
        100, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_mithril"
    )
    private val ADAMANTIUM_CHAINMAIL_ARMOR = armorMat(
        "adamantium_chainmail",
        mapOf(ArmorItem.Type.HELMET to 1280, ArmorItem.Type.CHESTPLATE to 2048, ArmorItem.Type.LEGGINGS to 1792, ArmorItem.Type.BOOTS to 1024),
        mapOf(ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 5, ArmorItem.Type.LEGGINGS to 4, ArmorItem.Type.BOOTS to 3),
        40, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_adamantium"
    )
    private val NETHERITE_CHAINMAIL_ARMOR = armorMat(
        "netherite_chainmail",
        mapOf(ArmorItem.Type.HELMET to 2560, ArmorItem.Type.CHESTPLATE to 4096, ArmorItem.Type.LEGGINGS to 3584, ArmorItem.Type.BOOTS to 2048),
        mapOf(ArmorItem.Type.HELMET to 3, ArmorItem.Type.CHESTPLATE to 5, ArmorItem.Type.LEGGINGS to 4, ArmorItem.Type.BOOTS to 3),
        15, SoundEvents.ARMOR_EQUIP_CHAIN, "repair_netherite"
    )

    private fun chainmail(name: String, mat: ArmorMaterial, type: ArmorItem.Type, matDur: Float, components: Int): RegistryObject<Item> =
        ITEMS.register(name) { ArmorItem(mat, type, Item.Properties().stacksTo(1).durability(chainDur(matDur, components))) }

    val MITHRIL_CHAINMAIL_HELMET = chainmail("mithril_chainmail_helmet", MITHRIL_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET, 64.0f, 5)
    val MITHRIL_CHAINMAIL_CHESTPLATE = chainmail("mithril_chainmail_chestplate", MITHRIL_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE, 64.0f, 8)
    val MITHRIL_CHAINMAIL_LEGGINGS = chainmail("mithril_chainmail_leggings", MITHRIL_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS, 64.0f, 7)
    val MITHRIL_CHAINMAIL_BOOTS = chainmail("mithril_chainmail_boots", MITHRIL_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS, 64.0f, 4)

    val ADAMANTIUM_CHAINMAIL_HELMET = chainmail("adamantium_chainmail_helmet", ADAMANTIUM_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET, 256.0f, 5)
    val ADAMANTIUM_CHAINMAIL_CHESTPLATE = chainmail("adamantium_chainmail_chestplate", ADAMANTIUM_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE, 256.0f, 8)
    val ADAMANTIUM_CHAINMAIL_LEGGINGS = chainmail("adamantium_chainmail_leggings", ADAMANTIUM_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS, 256.0f, 7)
    val ADAMANTIUM_CHAINMAIL_BOOTS = chainmail("adamantium_chainmail_boots", ADAMANTIUM_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS, 256.0f, 4)

    val NETHERITE_CHAINMAIL_HELMET = chainmail("netherite_chainmail_helmet", NETHERITE_CHAINMAIL_ARMOR, ArmorItem.Type.HELMET, 512.0f, 5)
    val NETHERITE_CHAINMAIL_CHESTPLATE = chainmail("netherite_chainmail_chestplate", NETHERITE_CHAINMAIL_ARMOR, ArmorItem.Type.CHESTPLATE, 512.0f, 8)
    val NETHERITE_CHAINMAIL_LEGGINGS = chainmail("netherite_chainmail_leggings", NETHERITE_CHAINMAIL_ARMOR, ArmorItem.Type.LEGGINGS, 512.0f, 7)
    val NETHERITE_CHAINMAIL_BOOTS = chainmail("netherite_chainmail_boots", NETHERITE_CHAINMAIL_ARMOR, ArmorItem.Type.BOOTS, 512.0f, 4)

    // ---- ICPM 特有食物（数值见 ICPMFoodProperties；碗装返还空碗）----
    val FLOUR = basic("flour") // 面粉：不可直接食用，仅合成材料
    private fun food(name: String, stack: Int, props: FoodProperties, bowl: Boolean = false): RegistryObject<Item> =
        ITEMS.register(name) {
            val p = Item.Properties().stacksTo(stack).food(props)
            Item(if (bowl) p.craftRemainder(Items.BOWL) else p)
        }

    val DOUGH = food("dough", 64, name.icpm.common.ICPMFoodProperties.DOUGH)
    val CHEESE = food("cheese", 64, name.icpm.common.ICPMFoodProperties.CHEESE)
    val CHOCOLATE = food("chocolate", 64, name.icpm.common.ICPMFoodProperties.CHOCOLATE)
    val ICE_CREAM = food("ice_cream", 4, name.icpm.common.ICPMFoodProperties.ICE_CREAM, true)
    val SORBET = food("sorbet", 4, name.icpm.common.ICPMFoodProperties.SORBET, true)
    val MASHED_POTATO = food("mashed_potato", 4, name.icpm.common.ICPMFoodProperties.MASHED_POTATO, true)
    val BEEF_STEW = food("beef_stew", 4, name.icpm.common.ICPMFoodProperties.BEEF_STEW, true)
    val CHICKEN_SOUP = food("chicken_soup", 4, name.icpm.common.ICPMFoodProperties.CHICKEN_SOUP, true)
    val VEGETABLE_SOUP = food("vegetable_soup", 4, name.icpm.common.ICPMFoodProperties.VEGETABLE_SOUP, true)
    val VEGETABLE_SOUP_CREAM = food("vegetable_soup_cream", 4, name.icpm.common.ICPMFoodProperties.VEGETABLE_SOUP_CREAM, true)
    val MUSHROOM_SOUP_CREAM = food("mushroom_soup_cream", 4, name.icpm.common.ICPMFoodProperties.MUSHROOM_SOUP_CREAM, true)
    val PUMPKIN_SOUP = food("pumpkin_soup", 4, name.icpm.common.ICPMFoodProperties.PUMPKIN_SOUP, true)
    val SALAD = food("salad", 4, name.icpm.common.ICPMFoodProperties.SALAD, true)
    val PORRIDGE = food("porridge", 4, name.icpm.common.ICPMFoodProperties.PORRIDGE, true)
    val CEREAL = food("cereal", 4, name.icpm.common.ICPMFoodProperties.CEREAL, true)

    // ---- 下界合金工具（R196 材质系数 512，攻击/速度同 Fabric 端）----
    // 口径：1.20.1 的 Tiers.NETHERITE 为原版等级，attackDamageBonus 与 Fabric 自定义
    // NETHERITE_TIER 有差异；此处沿用原版 Tier 以保证挖掘等级/修复材料正确，
    // 耐久与基础攻击参数严格保持 R196 数值。
    val NETHERITE_DAGGER = sword("netherite_dagger", 204800, Tiers.NETHERITE, 2, -1.8f)
    val NETHERITE_HATCHET = axe("netherite_hatchet", 204800, Tiers.NETHERITE, 2, -3.0f)
    val NETHERITE_WAR_HAMMER = pickaxe("netherite_war_hammer", 1024000, Tiers.NETHERITE, 2, -3.5f)
    val NETHERITE_BATTLE_AXE = axe("netherite_battle_axe", 819200, Tiers.NETHERITE, 4, -3.2f)
    val NETHERITE_SCYTHE = hoe("netherite_scythe", 409600, Tiers.NETHERITE, 1, -2.0f)
    val NETHERITE_MATTOCK = shovel("netherite_mattock", 819200, Tiers.NETHERITE, 1, -3.0f)
    val WOOD_CUDGEL = ITEMS.register("wood_cudgel") { Item(Item.Properties().stacksTo(1)) }

    // ---- 去咒药水（R196 ItemBottleOfDisenchanting：饮用解全部女巫诅咒，豁免禁饮）----
    val BOTTLE_OF_DISENCHANTING = ITEMS.register("bottle_of_disenchanting") {
        name.icpm.item.CurseCureItem(Item.Properties().stacksTo(1))
    }
}
