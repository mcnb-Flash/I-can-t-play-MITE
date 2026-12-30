package name.icpm

import net.minecraft.sounds.SoundEvents
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.state.BlockBehaviour
import net.minecraft.world.level.block.state.properties.BlockSetType
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.minecraft.world.level.block.SoundType
import name.icpm.block.BlockMetalAnvil
import name.icpm.block.ICPMStrongboxBlock
import name.icpm.block.ICPMBlueberryBushBlock
import name.icpm.block.BlockICPMWorkbench
import name.icpm.block.BlockICPMFlintWorkbench
import name.icpm.block.BlockRunestone
import name.icpm.block.EmeraldEnchantingTableBlock
import name.icpm.block.ICPMFurnaceBlock
import name.icpm.block.UnderworldPortalBlock
import name.icpm.block.ReturnPortalBlock
import name.icpm.block.HellPortalBlock
import name.icpm.block.ICPMSparkBlock
import name.icpm.item.ICPMMetalAnvilItem
import name.icpm.item.RunestoneItem
import name.icpm.item.FlintWorkbenchItem
import net.minecraft.world.level.block.FurnaceBlock
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument
import net.minecraftforge.registries.DeferredRegister
import net.minecraftforge.registries.ForgeRegistries
import net.minecraftforge.registries.RegistryObject

/**
 * ICPM · Forge 1.20.1 方块注册（DeferredRegister）。
 *
 * 首批量：核心金属矿石与存储块。属性忠实对应 R196 文档注释（硬度 / 抗爆 / 正确工具掉落）。
 * 挖掘等级（铁镐 / 秘银镐 / 艾德曼镐）通过 data 标签 `needs_<tier>_tool` + `mineable/pickaxe`
 * 在数据包层声明（见 `data/icpm/tags/blocks/`），代码层只设 `requiresCorrectToolForDrops()`。
 *
 * 后续批次再补：传送门 / 砧 / 工作台 / 熔炉 / 强箱 / 门 / 符文石等自定义方块。
 */
object ICPMBlocks {
    val BLOCKS: DeferredRegister<Block> = DeferredRegister.create(ForgeRegistries.BLOCKS, ICPM.MOD_ID)
    val BLOCK_ITEMS: DeferredRegister<Item> = DeferredRegister.create(ForgeRegistries.ITEMS, ICPM.MOD_ID)

    private fun register(name: String, properties: BlockBehaviour.Properties): RegistryObject<Block> {
        val block = BLOCKS.register(name) { Block(properties) }
        BLOCK_ITEMS.register(name) { BlockItem(block.get(), Item.Properties()) }
        return block
    }

    // ============ 矿石（R196 硬度 / 层级）============
    // 银矿：y 0-96，硬度 2.5，铁镐可挖
    val SILVER_ORE = register(
        "silver_ore",
        BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE)
            .strength(2.5f, 3.0f).requiresCorrectToolForDrops()
    )
    // 深板岩银矿：硬度 4.5
    val DEEPSLATE_SILVER_ORE = register(
        "deepslate_silver_ore",
        BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).sound(SoundType.DEEPSLATE)
            .strength(4.5f, 3.0f).requiresCorrectToolForDrops()
    )
    // 秘银矿：y 0-32，硬度 3.5，铁镐可挖
    val MITHRIL_ORE = register(
        "mithril_ore",
        BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE)
            .strength(3.5f, 3.0f).requiresCorrectToolForDrops()
    )
    // 深板岩秘银矿：硬度 5.5
    val DEEPSLATE_MITHRIL_ORE = register(
        "deepslate_mithril_ore",
        BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).sound(SoundType.DEEPSLATE)
            .strength(5.5f, 3.0f).requiresCorrectToolForDrops()
    )
    // 艾德曼矿：y 0-16，硬度 4.0，秘银镐可挖
    val ADAMANTIUM_ORE = register(
        "adamantium_ore",
        BlockBehaviour.Properties.of().mapColor(MapColor.STONE).sound(SoundType.STONE)
            .strength(4.0f, 3.0f).requiresCorrectToolForDrops()
    )
    // 深板岩艾德曼矿：硬度 6.0
    val DEEPSLATE_ADAMANTIUM_ORE = register(
        "deepslate_adamantium_ore",
        BlockBehaviour.Properties.of().mapColor(MapColor.DEEPSLATE).sound(SoundType.DEEPSLATE)
            .strength(6.0f, 3.0f).requiresCorrectToolForDrops()
    )

    // ============ 存储块 ============
    val SILVER_BLOCK = register(
        "silver_block",
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
            .strength(5.0f, 6.0f).requiresCorrectToolForDrops()
    )
    val ANCIENT_METAL_BLOCK = register(
        "ancient_metal_block",
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
            .strength(5.0f, 6.0f).requiresCorrectToolForDrops()
    )
    val MITHRIL_BLOCK = register(
        "mithril_block",
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
            .strength(5.0f, 6.0f).requiresCorrectToolForDrops()
    )
    val ADAMANTIUM_BLOCK = register(
        "adamantium_block",
        BlockBehaviour.Properties.of().mapColor(MapColor.METAL).sound(SoundType.METAL)
            .strength(5.0f, 6.0f).requiresCorrectToolForDrops()
    )

    // ============ 地幔（地下世界最底层，不可破坏）============
    val MANTLE = register(
        "mantle",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0f, 3600000.0f)
            .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
    )

    // ============ 地核（mantle 之下，不可破坏）============
    val CORE = register(
        "core",
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(-1.0f, 3600000.0f)
            .pushReaction(PushReaction.BLOCK)
    )

    // ============ 金属砧（3 阶段 × 7 金属）============
    private fun registerAnvil(name: String, metal: BlockMetalAnvil.MetalType, stage: Int): RegistryObject<Block> {
        val mapColor = if (metal == BlockMetalAnvil.MetalType.GOLD) MapColor.GOLD else MapColor.METAL
        val sound = if (metal == BlockMetalAnvil.MetalType.ADAMANTIUM || metal == BlockMetalAnvil.MetalType.NETHERITE)
            SoundType.NETHERITE_BLOCK else SoundType.METAL
        val block: RegistryObject<Block> = BLOCKS.register(name) {
            BlockMetalAnvil(metal, stage, BlockBehaviour.Properties.of().mapColor(mapColor)
                .strength(3.0f, 6.0f).sound(sound))
        }
        BLOCK_ITEMS.register(name) { ICPMMetalAnvilItem(block.get() as BlockMetalAnvil, Item.Properties()) }
        return block
    }

    val COPPER_ANVIL = registerAnvil("copper_anvil", BlockMetalAnvil.MetalType.COPPER, 0)
    val CHIPPED_COPPER_ANVIL = registerAnvil("chipped_copper_anvil", BlockMetalAnvil.MetalType.COPPER, 1)
    val DAMAGED_COPPER_ANVIL = registerAnvil("damaged_copper_anvil", BlockMetalAnvil.MetalType.COPPER, 2)
    val SILVER_ANVIL = registerAnvil("silver_anvil", BlockMetalAnvil.MetalType.SILVER, 0)
    val CHIPPED_SILVER_ANVIL = registerAnvil("chipped_silver_anvil", BlockMetalAnvil.MetalType.SILVER, 1)
    val DAMAGED_SILVER_ANVIL = registerAnvil("damaged_silver_anvil", BlockMetalAnvil.MetalType.SILVER, 2)
    val GOLD_ANVIL = registerAnvil("gold_anvil", BlockMetalAnvil.MetalType.GOLD, 0)
    val CHIPPED_GOLD_ANVIL = registerAnvil("chipped_gold_anvil", BlockMetalAnvil.MetalType.GOLD, 1)
    val DAMAGED_GOLD_ANVIL = registerAnvil("damaged_gold_anvil", BlockMetalAnvil.MetalType.GOLD, 2)
    val ANCIENT_METAL_ANVIL = registerAnvil("ancient_metal_anvil", BlockMetalAnvil.MetalType.ANCIENT_METAL, 0)
    val CHIPPED_ANCIENT_METAL_ANVIL = registerAnvil("chipped_ancient_metal_anvil", BlockMetalAnvil.MetalType.ANCIENT_METAL, 1)
    val DAMAGED_ANCIENT_METAL_ANVIL = registerAnvil("damaged_ancient_metal_anvil", BlockMetalAnvil.MetalType.ANCIENT_METAL, 2)
    val MITHRIL_ANVIL = registerAnvil("mithril_anvil", BlockMetalAnvil.MetalType.MITHRIL, 0)
    val CHIPPED_MITHRIL_ANVIL = registerAnvil("chipped_mithril_anvil", BlockMetalAnvil.MetalType.MITHRIL, 1)
    val DAMAGED_MITHRIL_ANVIL = registerAnvil("damaged_mithril_anvil", BlockMetalAnvil.MetalType.MITHRIL, 2)
    val ADAMANTIUM_ANVIL = registerAnvil("adamantium_anvil", BlockMetalAnvil.MetalType.ADAMANTIUM, 0)
    val CHIPPED_ADAMANTIUM_ANVIL = registerAnvil("chipped_adamantium_anvil", BlockMetalAnvil.MetalType.ADAMANTIUM, 1)
    val DAMAGED_ADAMANTIUM_ANVIL = registerAnvil("damaged_adamantium_anvil", BlockMetalAnvil.MetalType.ADAMANTIUM, 2)
    val NETHERITE_ANVIL = registerAnvil("netherite_anvil", BlockMetalAnvil.MetalType.NETHERITE, 0)
    val CHIPPED_NETHERITE_ANVIL = registerAnvil("chipped_netherite_anvil", BlockMetalAnvil.MetalType.NETHERITE, 1)
    val DAMAGED_NETHERITE_ANVIL = registerAnvil("damaged_netherite_anvil", BlockMetalAnvil.MetalType.NETHERITE, 2)

    // ============ 金属门（红石开门，金属音效）============
    private fun registerDoor(name: String): RegistryObject<Block> {
        val properties = BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(5.0f).noOcclusion()
        val block: RegistryObject<Block> = BLOCKS.register(name) { DoorBlock(properties, BlockSetType.IRON) }
        BLOCK_ITEMS.register(name) { BlockItem(block.get(), Item.Properties()) }
        return block
    }

    val SILVER_DOOR = registerDoor("silver_door")
    val GOLD_DOOR = registerDoor("gold_door")
    val ANCIENT_METAL_DOOR = registerDoor("ancient_metal_door")
    val MITHRIL_DOOR = registerDoor("mithril_door")
    val ADAMANTIUM_DOOR = registerDoor("adamantium_door")
    val NETHERITE_DOOR = registerDoor("netherite_door")

    // ============ 金属箱 / 强箱（仅所有者可开，27 槽，原版箱子 UI）============
    private fun registerStrongbox(name: String, metal: String): RegistryObject<Block> {
        val block: RegistryObject<Block> = BLOCKS.register(name) {
            ICPMStrongboxBlock(metal, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                .strength(3.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops())
        }
        BLOCK_ITEMS.register(name) { BlockItem(block.get(), Item.Properties()) }
        return block
    }

    val SILVER_STRONGBOX = registerStrongbox("silver_strongbox", "silver")
    val GOLD_STRONGBOX = registerStrongbox("gold_strongbox", "gold")
    val IRON_STRONGBOX = registerStrongbox("iron_strongbox", "iron")
    val ANCIENT_METAL_STRONGBOX = registerStrongbox("ancient_metal_strongbox", "ancient_metal")
    val MITHRIL_STRONGBOX = registerStrongbox("mithril_strongbox", "mithril")
    val ADAMANTIUM_STRONGBOX = registerStrongbox("adamantium_strongbox", "adamantium")
    val NETHERITE_STRONGBOX = registerStrongbox("netherite_strongbox", "netherite")

    // ============ 蓝莓丛（两态：age=1 有果可摘，age=0 空枝）============
    val BLUEBERRY_BUSH = BLOCKS.register("blueberry_bush") {
        ICPMBlueberryBushBlock(BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
            .instabreak().sound(SoundType.GRASS).noCollission().noOcclusion().randomTicks())
    }
    val BLUEBERRY_BUSH_ITEM = BLOCK_ITEMS.register("blueberry_bush") { BlockItem(BLUEBERRY_BUSH.get(), Item.Properties()) }

    // ============ 工作台（简化版：原版 3x3 合成；品质/时序/等级限制系统后续接入）============
    private fun registerWorkbench(name: String, tier: Int, display: String): RegistryObject<Block> {
        val block: RegistryObject<Block> = BLOCKS.register(name) {
            BlockICPMWorkbench(tier, display, BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
                .strength(2.5f, 3.0f).sound(SoundType.WOOD))
        }
        BLOCK_ITEMS.register(name) { BlockItem(block.get(), Item.Properties()) }
        return block
    }

    val FLINT_WORKBENCH = BLOCKS.register("flint_workbench") {
        BlockICPMFlintWorkbench(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
            .strength(2.0f, 3.0f).sound(SoundType.WOOD))
    }
    val FLINT_WORKBENCH_ITEM = BLOCK_ITEMS.register("flint_workbench") { FlintWorkbenchItem(FLINT_WORKBENCH.get(), Item.Properties()) }

    val COPPER_WORKBENCH = registerWorkbench("copper_workbench", 1, "铜工作台")
    val SILVER_WORKBENCH = registerWorkbench("silver_workbench", 1, "银工作台")
    val GOLD_WORKBENCH = registerWorkbench("gold_workbench", 1, "金工作台")
    val IRON_WORKBENCH = registerWorkbench("iron_workbench", 3, "铁工作台")
    val ANCIENT_METAL_WORKBENCH = registerWorkbench("ancient_metal_workbench", 4, "远古金属工作台")
    val MITHRIL_WORKBENCH = registerWorkbench("mithril_workbench", 5, "秘银工作台")
    val ADAMANTIUM_WORKBENCH = registerWorkbench("adamantium_workbench", 6, "艾德曼工作台")
    val NETHERITE_WORKBENCH = registerWorkbench("netherite_workbench", 7, "下界合金工作台")

    // ============ 绿宝石附魔台（右键开附魔界面）============
    val EMERALD_ENCHANTING_TABLE = BLOCKS.register("emerald_enchanting_table") {
        EmeraldEnchantingTableBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
            .strength(2.4f, 20.0f).lightLevel { 7 }.requiresCorrectToolForDrops())
    }
    val EMERALD_ENCHANTING_TABLE_ITEM = BLOCK_ITEMS.register("emerald_enchanting_table") { BlockItem(EMERALD_ENCHANTING_TABLE.get(), Item.Properties()) }

    // ============ 符文石（符文门框架 4 角；16 符文变体 × 3 金属）============
    private fun registerRunestone(name: String, metal: BlockRunestone.MetalType): RegistryObject<Block> {
        val block: RegistryObject<Block> = BLOCKS.register(name) {
            BlockRunestone(metal, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                .strength(2.4f, 20.0f).sound(SoundType.STONE).requiresCorrectToolForDrops())
        }
        BLOCK_ITEMS.register(name) { RunestoneItem(block.get(), Item.Properties()) }
        return block
    }

    val MITHRIL_RUNESTONE = registerRunestone("mithril_runestone", BlockRunestone.MetalType.MITHRIL)
    val ADAMANTIUM_RUNESTONE = registerRunestone("adamantium_runestone", BlockRunestone.MetalType.ADAMANTIUM)
    val NETHERITE_RUNESTONE = registerRunestone("netherite_runestone", BlockRunestone.MetalType.NETHERITE)

    // ============ 熔炉（简化版：继承原版 FurnaceBlock，复用熔炼/界面；热等级/大件限制后续接入）============
    private fun registerFurnace(
        name: String,
        maxHeatLevel: Int,
        acceptsLargeItems: Boolean,
        properties: BlockBehaviour.Properties
    ): RegistryObject<Block> {
        val block: RegistryObject<Block> = BLOCKS.register(name) {
            ICPMFurnaceBlock(maxHeatLevel, acceptsLargeItems, properties)
        }
        BLOCK_ITEMS.register(name) { BlockItem(block.get(), Item.Properties()) }
        return block
    }

    // 粘土熔炉：R196 BlockFurnaceClay，maxHeatLevel=1，不能烧大物品
    val CLAY_FURNACE = registerFurnace(
        "clay_furnace", 1, false,
        BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE)
            .instrument(NoteBlockInstrument.BASEDRUM).strength(2.5f)
            .lightLevel { state -> if (state.getValue(FurnaceBlock.LIT)) 13 else 0 }
            .sound(SoundType.GRAVEL)
    )
    // 硬化粘土熔炉：R196 BlockFurnaceHardenedClay，maxHeatLevel=1
    val HARDENED_CLAY_FURNACE = registerFurnace(
        "hardened_clay_furnace", 1, true,
        BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_ORANGE)
            .instrument(NoteBlockInstrument.BASEDRUM).strength(1.0f)
            .lightLevel { state -> if (state.getValue(FurnaceBlock.LIT)) 13 else 0 }
            .sound(SoundType.STONE)
    )
    // 沙石熔炉：R196 BlockFurnaceSandstone，maxHeatLevel=1
    val SANDSTONE_FURNACE = registerFurnace(
        "sandstone_furnace", 1, true,
        BlockBehaviour.Properties.of().mapColor(MapColor.SAND)
            .instrument(NoteBlockInstrument.BASEDRUM).strength(2.0f)
            .lightLevel { state -> if (state.getValue(FurnaceBlock.LIT)) 13 else 0 }
            .sound(SoundType.STONE)
    )
    // 黑曜石熔炉：R196 BlockFurnaceObsidian，maxHeatLevel=3（可烧岩浆、冶炼秘银矿）
    val OBSIDIAN_FURNACE = registerFurnace(
        "obsidian_furnace", 3, true,
        BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
            .instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
            .strength(50.0f, 1200.0f)
            .lightLevel { state -> if (state.getValue(FurnaceBlock.LIT)) 13 else 0 }
            .sound(SoundType.STONE)
    )
    // 地狱岩熔炉：R196 BlockFurnaceNetherrack，maxHeatLevel=4（烈焰棒级，可烧艾德曼矿）
    val NETHERRACK_FURNACE = registerFurnace(
        "netherrack_furnace", 4, true,
        BlockBehaviour.Properties.of().mapColor(MapColor.NETHER)
            .instrument(NoteBlockInstrument.BASEDRUM).strength(2.0f)
            .lightLevel { state -> if (state.getValue(FurnaceBlock.LIT)) 13 else 0 }
            .sound(SoundType.NETHERRACK)
    )

    // ============ 传送门（3 种：地下世界 / 返回 / 地狱；AXIS 轴 + 空碰撞，由事件处理点燃与传送）============
    private fun registerPortal(name: String): RegistryObject<Block> {
        val block: RegistryObject<Block> = BLOCKS.register(name) {
            when (name) {
                "underworld_portal" -> UnderworldPortalBlock(
                    BlockBehaviour.Properties.of().noCollission().noOcclusion().lightLevel { 11 }
                        .strength(-1.0f).sound(SoundType.GLASS)
                )
                "return_portal" -> ReturnPortalBlock(
                    BlockBehaviour.Properties.of().noCollission().noOcclusion().lightLevel { 11 }
                        .strength(-1.0f).sound(SoundType.GLASS)
                )
                else -> HellPortalBlock(
                    BlockBehaviour.Properties.of().noCollission().noOcclusion().lightLevel { 11 }
                        .strength(-1.0f).sound(SoundType.GLASS)
                )
            }
        }
        BLOCK_ITEMS.register(name) { BlockItem(block.get(), Item.Properties()) }
        return block
    }

    val UNDERWORLD_PORTAL = registerPortal("underworld_portal")
    val RETURN_PORTAL = registerPortal("return_portal")
    val HELL_PORTAL = registerPortal("hell_portal")

    // ============ 火花（R196 BlockSpark：打火石点燃的中间态，2 tick 后变火或消失）============
    val SPARK = BLOCKS.register("spark") {
        ICPMSparkBlock(
            BlockBehaviour.Properties.of().noCollission().instabreak().lightLevel { 15 }
        )
    }

    // ============ 枯死作物（R196 BlockCropsDead/BlockPotatoDead/BlockCarrotDead/BlockOnionDead）============
    // 旱死（未成熟）与疫病致死（BlockCrops:89/97）的目标方块。无 BlockItem、无随机刻、骨粉无效、
    // 破坏无掉落（空 loot_table data/icpm/loot_tables/blocks/dead_crop.json）。
    // 视觉阶段用 MITE RP 1.6.41 的 dead_crop_0-6 纹理。
    val DEAD_CROP: RegistryObject<Block> = BLOCKS.register("dead_crop") {
        name.icpm.block.ICPMDeadCropBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT)
                .noCollission().instabreak().sound(SoundType.CROP)
                .pushReaction(PushReaction.DESTROY)
        )
    }
}
