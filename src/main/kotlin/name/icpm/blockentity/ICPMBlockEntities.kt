package name.icpm.blockentity

import name.icpm.ICPM
import name.icpm.ICPMBlocks
import name.icpm.block.BlockMetalAnvil
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.entity.BlockEntityType
import net.minecraftforge.registries.DeferredRegister
import net.minecraftforge.registries.ForgeRegistries
import net.minecraftforge.registries.RegistryObject

/**
 * ICPM · Forge 1.20.1 方块实体注册（DeferredRegister）。
 *
 * metal_anvil：绑定 ICPM 全部金属砧变体 + 原版铁砧三态（旧存档兼容）。
 * vanilla_anvil：旧存档 id "vanilla_anvil" 的等价类型，仅绑原版砧。
 */
object ICPMBlockEntities {
    val BLOCK_ENTITIES: DeferredRegister<BlockEntityType<*>> =
        DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ICPM.MOD_ID)

    val METAL_ANVIL: RegistryObject<BlockEntityType<TileEntityMetalAnvil>> = BLOCK_ENTITIES.register("metal_anvil") {
        BlockEntityType.Builder.of(
            TileEntityMetalAnvil.Companion::create,
            *metalAnvilBlocks()
        ).build(null)
    }

    val VANILLA_ANVIL: RegistryObject<BlockEntityType<TileEntityMetalAnvil>> = BLOCK_ENTITIES.register("vanilla_anvil") {
        BlockEntityType.Builder.of(
            TileEntityMetalAnvil.Companion::create,
            Blocks.ANVIL, Blocks.CHIPPED_ANVIL, Blocks.DAMAGED_ANVIL
        ).build(null)
    }

    val STRONGBOX: RegistryObject<BlockEntityType<ICPMStrongboxBlockEntity>> = BLOCK_ENTITIES.register("strongbox") {
        BlockEntityType.Builder.of(
            { pos, state -> ICPMStrongboxBlockEntity(pos, state) },
            ICPMBlocks.SILVER_STRONGBOX.get(), ICPMBlocks.GOLD_STRONGBOX.get(), ICPMBlocks.IRON_STRONGBOX.get(),
            ICPMBlocks.ANCIENT_METAL_STRONGBOX.get(), ICPMBlocks.MITHRIL_STRONGBOX.get(),
            ICPMBlocks.ADAMANTIUM_STRONGBOX.get(), ICPMBlocks.NETHERITE_STRONGBOX.get()
        ).build(null)
    }

    private fun metalAnvilBlocks(): Array<net.minecraft.world.level.block.Block> {
        return arrayOf(
            ICPMBlocks.COPPER_ANVIL.get(), ICPMBlocks.SILVER_ANVIL.get(), ICPMBlocks.GOLD_ANVIL.get(),
            ICPMBlocks.ANCIENT_METAL_ANVIL.get(), ICPMBlocks.MITHRIL_ANVIL.get(),
            ICPMBlocks.ADAMANTIUM_ANVIL.get(), ICPMBlocks.NETHERITE_ANVIL.get(),
            ICPMBlocks.CHIPPED_COPPER_ANVIL.get(), ICPMBlocks.DAMAGED_COPPER_ANVIL.get(),
            ICPMBlocks.CHIPPED_SILVER_ANVIL.get(), ICPMBlocks.DAMAGED_SILVER_ANVIL.get(),
            ICPMBlocks.CHIPPED_GOLD_ANVIL.get(), ICPMBlocks.DAMAGED_GOLD_ANVIL.get(),
            ICPMBlocks.CHIPPED_ANCIENT_METAL_ANVIL.get(), ICPMBlocks.DAMAGED_ANCIENT_METAL_ANVIL.get(),
            ICPMBlocks.CHIPPED_MITHRIL_ANVIL.get(), ICPMBlocks.DAMAGED_MITHRIL_ANVIL.get(),
            ICPMBlocks.CHIPPED_ADAMANTIUM_ANVIL.get(), ICPMBlocks.DAMAGED_ADAMANTIUM_ANVIL.get(),
            ICPMBlocks.CHIPPED_NETHERITE_ANVIL.get(), ICPMBlocks.DAMAGED_NETHERITE_ANVIL.get()
        )
    }
}
