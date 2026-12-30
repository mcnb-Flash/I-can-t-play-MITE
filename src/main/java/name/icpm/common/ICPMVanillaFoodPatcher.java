package name.icpm.common;

import name.icpm.ICPM;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;

/**
 * 原版食物数值 / 可食用性补丁（1.21.1 版，取代 {@code ICPMFoodInjectionMixin}）。
 *
 * <p><b>为何不能用 mixin</b>：1.21.11 依赖 {@code Items.registerItem(ResourceKey, Function, Properties)}
 * + {@code Properties.setId} 两个钩子，它们在 1.21.1 均不存在（javap 核实：1.21.1 只有
 * {@code registerItem(String/ResourceLocation/ResourceKey, Item)} 三个重载）。
 *
 * <p><b>1.21.1 的做法</b>：模组初始化时反射改写原版 {@link Item} 的 {@code components} 字段
 * （{@code private final DataComponentMap}，javap 核实），为 {@link ICPMFoodProperties#VANILLA_FOODS}
 * 中的物品覆盖/新增 {@link net.minecraft.core.component.DataComponents#FOOD} 组件，并合并
 * {@link ICPMFoodProperties#VANILLA_FOOD_EFFECTS} 的进食效果（中毒等）。新创建的 ItemStack
 * 从 Item 默认组件继承，故对所有后续物品生效（含 {@code ICPMEdibleUseMixin} 读取 FOOD 的路径）。
 *
 * <p>整个流程包在 try/catch 内：反射去 final 若被 JDK 策略拒绝，仅打印告警、不阻断启动
 * （退化为"原版食物数值"，不影响游戏运行）。
 */
public final class ICPMVanillaFoodPatcher {

    private ICPMVanillaFoodPatcher() {
    }

    public static void patch() {
        try {
            int patched = applyAll();
            ICPM.LOGGER.info("[ICPM] vanilla food patched: {} items (FOOD component override)", patched);
        } catch (Throwable t) {
            ICPM.LOGGER.warn("[ICPM] vanilla food patch skipped (non-fatal): {}", t.toString());
        }
    }

    private static int applyAll() throws Exception {
        Field components = Item.class.getDeclaredField("components");
        components.setAccessible(true);
        int mods = components.getModifiers();
        if (Modifier.isFinal(mods)) {
            try {
                Field modifiers = Field.class.getDeclaredField("modifiers");
                modifiers.setAccessible(true);
                modifiers.setInt(components, mods & ~Modifier.FINAL);
            } catch (Throwable ignored) {
                // 个别 JDK 下无法去 final；继续尝试直接 set，失败则由外层 catch 兜底
            }
        }
        int patched = 0;
        for (Map.Entry<String, FoodProperties> entry : ICPMFoodProperties.VANILLA_FOODS.entrySet()) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("minecraft", entry.getKey()));
            if (item == null || item == Items.AIR) {
                continue;
            }
            FoodProperties food = buildFood(entry.getValue(), ICPMFoodProperties.VANILLA_FOOD_EFFECTS.get(entry.getKey()));
            DataComponentMap map = DataComponentMap.builder()
                    .addAll(item.components())
                    .set(DataComponents.FOOD, food)
                    .build();
            components.set(item, map);
            patched++;
        }
        return patched;
    }

    private static FoodProperties buildFood(FoodProperties base, List<Map.Entry<MobEffectInstance, Float>> effects) {
        FoodProperties.Builder builder = new FoodProperties.Builder()
                .nutrition(base.nutrition())
                .saturationModifier(base.saturation());
        if (base.canAlwaysEat()) {
            builder.alwaysEdible();
        }
        if (effects != null) {
            for (Map.Entry<MobEffectInstance, Float> effect : effects) {
                builder.effect(effect.getKey(), effect.getValue());
            }
        }
        return builder.build();
    }
}
