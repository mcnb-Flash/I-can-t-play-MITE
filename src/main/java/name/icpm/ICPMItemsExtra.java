package name.icpm;

import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * ICPM 额外物品注册（纯 Java，不依赖 Kotlin）。
 *
 * 用于那些 Kotlin 主体 {@code ICPMItems} 未覆盖、但 R196 移植需要的物品
 * （例如 {@code glass_shard} 玻璃碎片）。沿用 Forge 标准 {@link DeferredRegister}，
 * 在 MOD 事件总线构造期完成注册；lang / 模型资源由 assets/icpm 下已有条目承载。
 *
 * 说明：本类自挂载到 MOD 总线（@Mod.EventBusSubscriber 触发类加载，
 * 静态块在 mod 构造期内执行），无需改动 Kotlin 的 ICPM 入口。
 */
@Mod.EventBusSubscriber(modid = "icpm", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ICPMItemsExtra {

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, "icpm");

    /** 玻璃碎片：玻璃/玻璃板被破坏时掉落（R196 BlockGlass.dropBlockAsItem）。 */
    public static final RegistryObject<Item> GLASS_SHARD =
            ITEMS.register("glass_shard", () -> new Item(new Item.Properties().stacksTo(64)));

    static {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
    }

    private ICPMItemsExtra() {
    }
}
