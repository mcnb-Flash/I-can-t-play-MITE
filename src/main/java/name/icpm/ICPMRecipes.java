package name.icpm;

import name.icpm.recipe.CoinUncraftRecipe;
import name.icpm.recipe.ShieldAttachRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/**
 * ICPM 自定义配方序列化器注册（纯 Java，不依赖 Kotlin）。
 *
 * <p>沿用 {@code ICPMItemsExtra} 的自挂载范式：{@code @Mod.EventBusSubscriber} 触发类加载，
 * 静态块在 MOD 构造期把 {@link DeferredRegister} 挂到 MOD 事件总线完成注册；无需改动 Kotlin 入口。
 */
@Mod.EventBusSubscriber(modid = "icpm", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ICPMRecipes {

    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, "icpm");

    /** 金属币分解配方（币 → 粒，拆解返还经验）序列化器。 */
    public static final RegistryObject<RecipeSerializer<?>> COIN_UNCRAFT =
            RECIPE_SERIALIZERS.register("coin_uncraft", CoinUncraftRecipe.Serializer::new);

    /** 装盾配方（ICPM 工具 + minecraft:shield → 同工具带 ShieldAttached NBT 标记）序列化器。 */
    public static final RegistryObject<RecipeSerializer<?>> SHIELD_ATTACH =
            RECIPE_SERIALIZERS.register("shield_attach", ShieldAttachRecipe.Serializer::new);

    static {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        RECIPE_SERIALIZERS.register(bus);
    }

    private ICPMRecipes() {
    }
}
