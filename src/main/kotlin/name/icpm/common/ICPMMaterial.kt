package name.icpm.common

import net.minecraft.world.level.material.MapColor

/**
 * ICPM 方块材质系统（基于 1.6.4-ICPM R196 反编译 Material.java；Forge 1.20.1）。
 *
 * 完整复现 ICPM 方块材质属性（is_metal / is_rocky_mineral / requires_tool / 可燃 / 溶于水 /
 * 受酸腐蚀 / 受熔岩伤害 / min_harvest_level / full_block_hardness / max_quality 等）。
 * Builder 式 setter（返回 this）供 [ICPMMaterials] 流式定义。
 */
class ICPMMaterial {

    // 基础属性
    var isLiquid = false
    var isEdible = false
    var isDrinkable = false
    var canCatchFire = false
    var canBurnAsFuelSource = false
    var isHarmedByFire = false
    var canDouseFire = false
    var dissolvesInWater = false
    var isReplaceable = false
    var isTranslucent = false
    var isMetal = false
    var isRockyMineral = false
    var isCrystal = false
    var requiresTool = false
    var isHarmedByLava = true
    var isHarmedByPepsin = false
    var isHarmedByAcid = true

    // 数值属性
    var mapColor: MapColor? = null
    var mobilityFlag = 0
    var durability = 0f
    var enchantability = 0
    var name: String = ""
    var fullBlockHardness = 0f
    var minHarvestLevel = 0
    var maxQuality = 3.0f // 默认到"优秀"品质

    constructor(name: String) : this(name, null)

    constructor(name: String, mapColor: MapColor?) {
        this.name = name
        this.mapColor = mapColor
    }

    constructor(enumMaterial: ICPMDurability.Material) {
        this.name = enumMaterial.name.lowercase()
        this.durability = enumMaterial.getFactor()
        this.enchantability = enumMaterial.getEnchant()
        this.maxQuality = getMaxQualityForMaterial(enumMaterial)
    }

    private fun getMaxQualityForMaterial(material: ICPMDurability.Material): Float = when (material) {
        ICPMDurability.Material.WOOD, ICPMDurability.Material.FLINT, ICPMDurability.Material.OBSIDIAN,
        ICPMDurability.Material.NETHERRACK, ICPMDurability.Material.QUARTZ, ICPMDurability.Material.GLASS -> 1.0f
        ICPMDurability.Material.COPPER, ICPMDurability.Material.SILVER, ICPMDurability.Material.GOLD,
        ICPMDurability.Material.EMERALD -> 1.5f
        ICPMDurability.Material.IRON, ICPMDurability.Material.ANCIENT_METAL, ICPMDurability.Material.DIAMOND,
        ICPMDurability.Material.RUSTED_IRON -> 2.5f
        ICPMDurability.Material.MITHRIL, ICPMDurability.Material.ADAMANTIUM, ICPMDurability.Material.NETHERITE -> 3.0f
        ICPMDurability.Material.LEATHER -> 1.0f
    }

    fun isSolid(): Boolean = true

    // ==================== Setter ====================

    fun setMapColor(mapColor: MapColor?): ICPMMaterial { this.mapColor = mapColor; return this }
    fun setDurability(durability: Float): ICPMMaterial { this.durability = durability; return this }
    fun setEnchantability(enchantability: Int): ICPMMaterial { this.enchantability = enchantability; return this }
    fun setName(name: String): ICPMMaterial { this.name = name; return this }
    fun setFullBlockHardness(hardness: Float): ICPMMaterial { this.fullBlockHardness = hardness; return this }
    fun setMinHarvestLevel(level: Int): ICPMMaterial { this.minHarvestLevel = level; return this }
    fun setLiquid(): ICPMMaterial { isLiquid = true; isHarmedByAcid = false; return this }
    fun setEdible(): ICPMMaterial { isEdible = true; return this }
    fun setDrinkable(): ICPMMaterial { isDrinkable = true; return this }
    fun setTranslucent(): ICPMMaterial { isTranslucent = true; return this }
    fun setRequiresTool(): ICPMMaterial { requiresTool = true; return this }
    fun setFlammability(canCatchFire: Boolean, canBurn: Boolean, harmedByFire: Boolean): ICPMMaterial {
        this.canCatchFire = canCatchFire; this.canBurnAsFuelSource = canBurn; this.isHarmedByFire = harmedByFire
        return this
    }
    fun setHarmedByLava(harmed: Boolean): ICPMMaterial { isHarmedByLava = harmed; return this }
    fun setHarmedByPepsin(): ICPMMaterial { isHarmedByPepsin = true; return this }
    fun setHarmedByAcid(harmed: Boolean): ICPMMaterial { isHarmedByAcid = harmed; return this }
    fun setCanDouseFire(): ICPMMaterial { setFlammability(false, false, true); canDouseFire = true; return this }
    fun setDissolvesInWater(): ICPMMaterial { dissolvesInWater = true; return this }
    fun setReplaceable(): ICPMMaterial { isReplaceable = true; return this }
    fun setMetal(harmedByAcid: Boolean): ICPMMaterial { isMetal = true; setHarmedByAcid(harmedByAcid); return this }
    fun setRockyMineral(): ICPMMaterial = setRockyMineral(false)
    fun setRockyMineral(isCrystal: Boolean): ICPMMaterial {
        isRockyMineral = true; this.isCrystal = isCrystal; isHarmedByAcid = false
        return this
    }
    fun setMaxQuality(maxQuality: Float): ICPMMaterial { this.maxQuality = maxQuality; return this }
}
