package name.icpm

import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.ItemStack
import net.minecraftforge.registries.DeferredRegister

/**
 * ICPM · Forge 1.20.1 创造栏（CreativeModeTab）。
 *
 * 注册方式不同于 Fabric 的 `FabricItemGroup.builder()`——Forge 用
 * [DeferredRegister] 挂到 [Registries.CREATIVE_MODE_TAB]，并在 `displayItems`
 * 回调里枚举本模组的物品 / 方块物品。
 */
object ICPMTabs {
    val TABS: DeferredRegister<CreativeModeTab> =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ICPM.MOD_ID)

    val ICPM_TAB = TABS.register("icpm") {
        CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.icpm"))
            .icon { ItemStack(ICPMItems.SILVER_INGOT.get()) }
            .displayItems { _: CreativeModeTab.ItemDisplayParameters, output: CreativeModeTab.Output ->
                // 物品
                ICPMItems.ITEMS.entries.forEach { output.accept(it.get().defaultInstance) }
                // 方块物品（矿 / 存储块）
                ICPMBlocks.BLOCK_ITEMS.entries.forEach { output.accept(it.get().defaultInstance) }
            }
            .build()
    }
}
