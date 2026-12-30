package name.icpm.common;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.Set;

/**
 * ICPM 方块硬度（基于 1.6.4-ICPM R196 BlockHardness 表；Forge 1.20.1，纯 Java）。
 * 由 Kotlin 版本迁移而来；原 {@code get} 为 @JvmStatic，Java 侧以静态方式调用。
 */
public final class ICPMBlockHardness {

    private static final Map<String, Float> R196_HARDNESS = Map.ofEntries(
            Map.entry("obsidian", 8.0f),
            Map.entry("netherrack", 4.0f),
            Map.entry("glowstone", 3.0f),
            Map.entry("nether_bricks", 4.0f),
            Map.entry("red_nether_bricks", 4.0f),
            Map.entry("cobweb", 0.1f),
            Map.entry("glass", 0.1f),
            Map.entry("glass_pane", 0.02f),
            Map.entry("sandstone", 1.0f),
            Map.entry("red_sandstone", 1.0f),
            Map.entry("furnace", 1.5f),
            Map.entry("bricks", 1.5f),
            Map.entry("stone_bricks", 2.0f),
            Map.entry("clay", 1.0f),
            Map.entry("ice", 1.0f),
            Map.entry("coal_ore", 1.5f),
            Map.entry("deepslate_coal_ore", 1.5f),
            Map.entry("iron_ore", 3.0f),
            Map.entry("deepslate_iron_ore", 3.0f),
            Map.entry("gold_ore", 2.5f),
            Map.entry("deepslate_gold_ore", 2.5f),
            Map.entry("diamond_ore", 2.5f),
            Map.entry("deepslate_diamond_ore", 2.5f),
            Map.entry("emerald_ore", 2.5f),
            Map.entry("deepslate_emerald_ore", 2.5f),
            Map.entry("lapis_ore", 2.0f),
            Map.entry("deepslate_lapis_ore", 2.0f),
            Map.entry("redstone_ore", 2.0f),
            Map.entry("deepslate_redstone_ore", 2.0f),
            Map.entry("copper_ore", 2.5f),
            Map.entry("deepslate_copper_ore", 2.5f)
    );

    private static final Set<String> FOLIAGE_PATHS = Set.of(
            "grass", "tall_grass", "fern", "large_fern", "bush", "dead_bush",
            "red_mushroom", "brown_mushroom", "sweet_berry_bush",
            "warped_fungus", "crimson_fungus", "nether_sprouts",
            "weeping_vines", "twisting_vines", "hanging_roots"
    );

    private ICPMBlockHardness() {
    }

    @SuppressWarnings("deprecation")
    public static float get(Level level, BlockPos pos, BlockState state) {
        if (state.is(BlockTags.LOGS)) {
            return 1.0f;
        }
        if (state.is(BlockTags.PLANKS)) {
            return 0.667f;
        }
        if (isWoodenFamily(state)) {
            return 0.5f;
        }
        if (isFoliage(state)) {
            return 0.0f;
        }
        ResourceLocation rl = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        if (rl != null) {
            Float h = R196_HARDNESS.get(rl.getPath());
            if (h != null) {
                return h;
            }
        }
        return state.getDestroySpeed(level, pos);
    }

    private static boolean isWoodenFamily(BlockState state) {
        return state.is(BlockTags.WOODEN_FENCES)
                || state.is(BlockTags.FENCE_GATES)
                || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.WOODEN_TRAPDOORS)
                || state.is(BlockTags.WOODEN_PRESSURE_PLATES)
                || state.is(BlockTags.WOODEN_BUTTONS)
                || state.is(BlockTags.WOODEN_STAIRS)
                || state.is(BlockTags.WOODEN_SLABS);
    }

    private static boolean isFoliage(BlockState state) {
        ResourceLocation rl = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        String path = rl != null ? rl.getPath() : null;
        return path != null && FOLIAGE_PATHS.contains(path)
                || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.SMALL_FLOWERS);
    }
}
