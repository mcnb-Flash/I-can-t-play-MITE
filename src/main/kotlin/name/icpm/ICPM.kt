package name.icpm

import net.minecraftforge.fml.common.Mod
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext
import net.minecraft.core.Holder
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.effect.MobEffect
import name.icpm.blockentity.ICPMBlockEntities
import name.icpm.entity.ICPMEntities
import name.icpm.ICPMMenus

/**
 * ICPM · Forge 1.20.1 入口。
 *
 * 与 Fabric / NeoForge 两棵树同源：mod id 统一 [MOD_ID]，产物名统一
 * `ICPM-<mod_version>-1.20.1-forge.jar`。
 *
 * 注册策略（区别于 Fabric 的 `Registry.register` 急切注册）：
 * Forge 用 [net.minecraftforge.registries.DeferredRegister]，在构造期登记供应商，
 * 由 mod 事件总线在正确的 RegistryEvent 阶段统一落地。
 */
@Mod(ICPM.MOD_ID)
class ICPM {
    init {
        val bus = FMLJavaModLoadingContext.get().modEventBus

        // 注册顺序：方块 → 实体 → 物品（含生成蛋，生成蛋供应商惰性取 entity.get()，
        // 必须保证 ENTITY_TYPE 注册先于 ITEM，否则 RegistryObject.get() 空指针）。
        // 方块必须先于其 BlockItem 注册（BlockItem 供应商惰性取 block.get()）。
        ICPMBlocks.BLOCKS.register(bus)
        ICPMEntities.ENTITIES.register(bus)
        ICPMItems.ITEMS.register(bus)
        ICPMBlocks.BLOCK_ITEMS.register(bus)
        ICPMTabs.TABS.register(bus)
        // 方块实体（金属砧等）
        ICPMBlockEntities.BLOCK_ENTITIES.register(bus)
        // 容器菜单（金属砧等）
        ICPMMenus.MENUS.register(bus)
        // 自定义状态效果（女巫诅咒 / 女巫低吟）
        ICPMEffects.MOB_EFFECTS.register(bus)

        // 显式挂载 ICPMEntities 内的事件处理器（@Mod.EventBusSubscriber 嵌套对象在 Forge+Kotlin 下
        // 不一定被自动扫描到；且 FMLCommonSetupEvent 属 MOD 总线，不能挂 FORGE 总线）。
        // 实体属性（EntityAttributeCreationEvent）与生成规则（FMLCommonSetupEvent）均需在 MOD 总线注册。
        bus.register(ICPMEntities.AttributeRegistration)
        bus.register(ICPMEntities.SpawnRegistration)

        // 全局配置 config/icpm.json（启动加载）
        name.icpm.common.ICPMConfig.init()

        // 方块材质定义（ICPMMaterialHelper / 耐久计算依赖）
        name.icpm.common.ICPMMaterials.registerAll()

        // 网络通道（SimpleChannel：桶放源头 / 营养同步）
        name.icpm.network.ICPMNetwork.register()
    }

    companion object {
        const val MOD_ID = "icpm"

        /** 女巫诅咒 Holder（amplifier = curse.id-1 编码类型）。惰性取，确保注册已完成。 */
        val WITCH_CURSE_HOLDER: Holder<MobEffect> by lazy {
            BuiltInRegistries.MOB_EFFECT.wrapAsHolder(ICPMEffects.WITCH_CURSE.get())
        }

        /** 女巫低吟 Holder（独立效果，可与普通诅咒并存）。 */
        val WITCH_WHISPER_HOLDER: Holder<MobEffect> by lazy {
            BuiltInRegistries.MOB_EFFECT.wrapAsHolder(ICPMEffects.WITCH_WHISPER.get())
        }

        /** 营养不良 Holder（蛋白或植物营养素归零时施加，仅 HUD 显示；惩罚在 ICPMFoodStats 内）。 */
        val MALNUTRITION_HOLDER: Holder<MobEffect> by lazy {
            BuiltInRegistries.MOB_EFFECT.wrapAsHolder(ICPMEffects.MALNUTRITION.get())
        }
    }
}
