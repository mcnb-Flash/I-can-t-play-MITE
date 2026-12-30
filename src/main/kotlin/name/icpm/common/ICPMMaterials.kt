package name.icpm.common

import net.minecraft.world.level.material.MapColor

/**
 * ICPM 材质定义（基于 1.6.4-ICPM R196 registerMaterials() 顺序；Forge 1.20.1）。
 *
 * 经 [registerAll] 在启动时填充各材质实例（ICPM 入口调用）。
 */
object ICPMMaterials {

    lateinit var air: ICPMMaterial
    lateinit var leather: ICPMMaterial
    lateinit var wood: ICPMMaterial
    lateinit var flint: ICPMMaterial
    lateinit var stone: ICPMMaterial
    lateinit var obsidian: ICPMMaterial
    lateinit var rusted_iron: ICPMMaterial
    lateinit var copper: ICPMMaterial
    lateinit var silver: ICPMMaterial
    lateinit var gold: ICPMMaterial
    lateinit var iron: ICPMMaterial
    lateinit var ancient_metal: ICPMMaterial
    lateinit var mithril: ICPMMaterial
    lateinit var adamantium: ICPMMaterial
    lateinit var netherrack: ICPMMaterial
    lateinit var glass: ICPMMaterial
    lateinit var quartz: ICPMMaterial
    lateinit var emerald: ICPMMaterial
    lateinit var diamond: ICPMMaterial
    lateinit var grass: ICPMMaterial
    lateinit var dirt: ICPMMaterial
    lateinit var redstone: ICPMMaterial
    lateinit var anvil: ICPMMaterial
    lateinit var water: ICPMMaterial
    lateinit var lava: ICPMMaterial

    /** 初始化所有 ICPM 材质定义（严格按 R196 registerMaterials() 顺序）。 */
    fun registerAll() {
        // air 是透明材质，跳过

        leather = ICPMMaterial(ICPMDurability.Material.LEATHER)
            .setName("leather")
            .setMapColor(MapColor.COLOR_ORANGE)
            .setFlammability(true, false, true)
            .setHarmedByPepsin()

        wood = ICPMMaterial(ICPMDurability.Material.WOOD)
            .setMapColor(MapColor.WOOD)
            .setFlammability(true, true, true)
            .setMinHarvestLevel(0)

        flint = ICPMMaterial(ICPMDurability.Material.FLINT)
            .setMapColor(MapColor.STONE)
            .setRockyMineral()
            .setRequiresTool()
            .setMinHarvestLevel(2)

        stone = ICPMMaterial("stone", MapColor.STONE)
            .setRockyMineral()
            .setRequiresTool()
            .setMinHarvestLevel(2)

        obsidian = ICPMMaterial(ICPMDurability.Material.OBSIDIAN)
            .setMapColor(MapColor.COLOR_BLACK)
            .setRockyMineral()
            .setRequiresTool()
            .setMinHarvestLevel(3)

        rusted_iron = ICPMMaterial(ICPMDurability.Material.RUSTED_IRON)
            .setMapColor(MapColor.COLOR_BROWN)
            .setMetal(true)
            .setRequiresTool()
            .setMinHarvestLevel(2)

        copper = ICPMMaterial(ICPMDurability.Material.COPPER)
            .setMapColor(MapColor.COLOR_ORANGE)
            .setMetal(true)
            .setRequiresTool()
            .setMinHarvestLevel(2)

        silver = ICPMMaterial(ICPMDurability.Material.SILVER)
            .setMapColor(MapColor.COLOR_LIGHT_GRAY)
            .setMetal(true)
            .setRequiresTool()
            .setMinHarvestLevel(2)

        gold = ICPMMaterial(ICPMDurability.Material.GOLD)
            .setMapColor(MapColor.GOLD)
            .setMetal(false) // 金在 ICPM 中不算"金属"，因为不耐酸
            .setRequiresTool()
            .setMinHarvestLevel(2)

        iron = ICPMMaterial(ICPMDurability.Material.IRON)
            .setMapColor(MapColor.METAL)
            .setMetal(true)
            .setRequiresTool()
            .setMinHarvestLevel(3)

        ancient_metal = ICPMMaterial(ICPMDurability.Material.ANCIENT_METAL)
            .setMapColor(MapColor.COLOR_PURPLE)
            .setMetal(true)
            .setRequiresTool()
            .setMinHarvestLevel(3)

        mithril = ICPMMaterial(ICPMDurability.Material.MITHRIL)
            .setMapColor(MapColor.COLOR_LIGHT_BLUE)
            .setMetal(false) // 秘银不算金属
            .setRequiresTool()
            .setMinHarvestLevel(4)

        adamantium = ICPMMaterial(ICPMDurability.Material.ADAMANTIUM)
            .setMapColor(MapColor.COLOR_GREEN)
            .setMetal(false) // 艾德曼不算金属
            .setHarmedByLava(false) // 不受熔岩伤害
            .setRequiresTool()
            .setMinHarvestLevel(5)

        netherrack = ICPMMaterial(ICPMDurability.Material.NETHERRACK)
            .setFlammability(true, false, false)
            .setHarmedByLava(false)
            .setMapColor(MapColor.COLOR_RED)
            .setRockyMineral()
            .setRequiresTool()
            .setMinHarvestLevel(2)

        glass = ICPMMaterial(ICPMDurability.Material.GLASS)
            .setMapColor(MapColor.NONE)
            .setRockyMineral(true) // 是水晶
            .setTranslucent()

        quartz = ICPMMaterial(ICPMDurability.Material.QUARTZ)
            .setMapColor(MapColor.QUARTZ)
            .setRockyMineral(true)
            .setRequiresTool()
            .setMinHarvestLevel(2)

        emerald = ICPMMaterial(ICPMDurability.Material.EMERALD)
            .setMapColor(MapColor.EMERALD)
            .setRockyMineral(true)
            .setRequiresTool()
            .setMinHarvestLevel(3)

        diamond = ICPMMaterial(ICPMDurability.Material.DIAMOND)
            .setMapColor(MapColor.DIAMOND)
            .setRockyMineral(true)
            .setRequiresTool()
            .setMinHarvestLevel(4)

        grass = ICPMMaterial("grass", MapColor.GRASS)
            .setFlammability(true, false, true)

        dirt = ICPMMaterial("dirt", MapColor.DIRT)

        redstone = ICPMMaterial(ICPMDurability.Material.RUSTED_IRON)
            .setName("redstone")
            .setMapColor(MapColor.COLOR_RED)
            .setRockyMineral()
            .setRequiresTool()
            .setMinHarvestLevel(2)

        anvil = ICPMMaterial("anvil", MapColor.METAL)

        water = ICPMMaterial("water", MapColor.WATER).setLiquid()
        lava = ICPMMaterial("lava", MapColor.FIRE).setLiquid()
    }
}
