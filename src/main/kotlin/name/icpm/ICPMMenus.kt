package name.icpm

import net.minecraft.world.inventory.MenuType
import name.icpm.inventory.ICPMWorkbenchMenu
import name.icpm.inventory.MetalAnvilMenu
import net.minecraftforge.common.extensions.IForgeMenuType
import net.minecraftforge.registries.DeferredRegister
import net.minecraftforge.registries.ForgeRegistries
import net.minecraftforge.registries.RegistryObject

/**
 * ICPM · Forge 1.20.1 容器菜单注册。
 *
 * 与 Fabric 差异：1.20.1 的 [MenuType] 构造器 supplier 仅 `(int, Inventory)`（无 FriendlyByteBuf），
 * 需要携带额外数据（如方块坐标）时须用 Forge 扩展 [IForgeMenuType.create]，其工厂签名为
 * `(int, Inventory, FriendlyByteBuf) -> T`，与 [MetalAnvilMenu.create] 一致。
 */
object ICPMMenus {
    val MENUS: DeferredRegister<MenuType<*>> =
        DeferredRegister.create(ForgeRegistries.MENU_TYPES, ICPM.MOD_ID)

    val METAL_ANVIL_MENU: RegistryObject<MenuType<MetalAnvilMenu>> = MENUS.register("metal_anvil_menu") {
        IForgeMenuType.create { syncId, inventory, buf -> MetalAnvilMenu.create(syncId, inventory, buf) }
    }

    /** ICPM 工作台（3x3）：带坐标 / tier，客户端与服务端均构造 ICPMWorkbenchMenu */
    val WORKBENCH_MENU: RegistryObject<MenuType<ICPMWorkbenchMenu>> = MENUS.register("workbench_menu") {
        IForgeMenuType.create { syncId, inventory, buf -> ICPMWorkbenchMenu.create(syncId, inventory, buf) }
    }
}
