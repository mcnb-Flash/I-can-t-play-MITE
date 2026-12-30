package name.icpm.feature.blockhardness;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

/**
 * ICPM 方块硬度（地基机制③，R196 1.6.4 移植）。
 *
 * <p>结构参考主树 {@code forge/1.20.1/.../ICPMBlockHardness.java} 的「分类 + 精选名称表 + 原版回退」
 * 可扩展查找机制（1.12.2 相对 1.6.4 多出大量方块，逐块加属性不可行，故用此机制）。
 * 但数值<b>不抄主树那张表</b>——主树的 {@code R196_HARDNESS} 用了 {@code BlockHardness} 常量
 * （obsidian=8、netherrack=4、glowstone=3、glass=0.1…），而 R196 真实生效值以
 * {@code Block.java} 构造里的字面量为准（obsidian=2.4、netherrack=1.6、glowstone=0.3、glass=2.0…），
 * {@code BlockHardness} 常量仅在 Block.java 未用字面量覆盖时生效。本表即按此「字面量优先、否则常量」规则填出真值。
 *
 * <p>判决源：{@code E:/MITE R196空壳/.../src_deobf/net/minecraft/src/Block.java}（setHardness 字面量）
 * 与 {@code BlockHardness.java}（常量）。材质派生值已解析：
 * stone=dirt=grass=Material.dirt.getFullBlockHardness()=0.5；wood=1.2 → planks=1.2*2/3=0.8、log=1.2；
 * leaves=Material.tree_leaves.getFullBlockHardness()=0.2；sand=0.4；snow=0.4/8=0.05。
 *
 * <p>查找顺序：① 精选表（R196 真值，按 registry path）→ ② 材质分类（主树写法：log/planks/wood/foliage）
 * → ③ 原版回退（R196 未定义的 1.12.2 新增方块，保持原版）。液体不覆盖（交给原版，液体本不可采）。
 */
public final class ICPMBlockHardness {

    /** R196 硬度真值表：registry path（不含命名空间）→ 硬度。-1f 为「无覆盖」哨兵，绝不出现在此表。 */
    private static final Map<String, Float> R196_HARDNESS = new HashMap<>();
    static {
        // —— 基础地形（Block.java 字面量 / BlockHardness 常量已解析）——
        R196_HARDNESS.put("stone", 2.4f);          // BlockHardness.stone = Material.stone.getFullBlockHardness()
        R196_HARDNESS.put("grass", 0.5f);          // BlockHardness.grass = dirt 硬度
        R196_HARDNESS.put("dirt", 0.5f);
        R196_HARDNESS.put("cobblestone", 2.0f);    // Block.java:2470 字面量（常量 1.5 被覆盖）
        R196_HARDNESS.put("planks", 0.8f);         // BlockHardness.planks = wood*2/3 = 1.2*0.667
        R196_HARDNESS.put("gravel", 0.6f);         // Block.java:2479 字面量（常量 0.8 被覆盖）
        R196_HARDNESS.put("sand", 0.4f);           // Material.sand.getFullBlockHardness()
        R196_HARDNESS.put("snow", 0.05f);          // Block.java:2544 字面量
        R196_HARDNESS.put("snow_block", 0.4f);     // BlockHardness.blockSnow = craftedSnow 硬度
        R196_HARDNESS.put("ice", 1.0f);            // Block.java:2545 字面量（常量=wood=1.2 被覆盖）

        // —— 植物 /  foliage ——
        R196_HARDNESS.put("sapling", 0.02f);
        R196_HARDNESS.put("tallgrass", 0.02f);
        R196_HARDNESS.put("deadbush", 0.02f);
        R196_HARDNESS.put("reeds", 0.08f);         // Block.java:2549 字面量（常量 0.04 被覆盖）
        R196_HARDNESS.put("waterlily", 0.02f);
        R196_HARDNESS.put("vine", 0.2f);           // Block.java:2571 字面量（常量 0.1 被覆盖）
        R196_HARDNESS.put("pumpkin_stem", 0.02f);
        R196_HARDNESS.put("melon_stem", 0.02f);
        R196_HARDNESS.put("yellow_flower", 0.0f);
        R196_HARDNESS.put("red_flower", 0.0f);
        R196_HARDNESS.put("brown_mushroom", 0.0f);
        R196_HARDNESS.put("red_mushroom", 0.0f);
        R196_HARDNESS.put("cocoa", 0.2f);          // Block.java:2592 字面量（常量 0.1 被覆盖）
        R196_HARDNESS.put("mycelium", 0.6f);       // Block.java:2575 字面量（常量 0.1 被覆盖）
        R196_HARDNESS.put("leaves", 0.2f);         // Material.tree_leaves.getFullBlockHardness()
        R196_HARDNESS.put("leaves2", 0.2f);
        R196_HARDNESS.put("brown_mushroom_block", 0.2f);
        R196_HARDNESS.put("red_mushroom_block", 0.2f);
        R196_HARDNESS.put("cactus", 0.4f);         // Block.java:2547 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("flower_pot", 0.0f);

        // —— 矿石 ——
        R196_HARDNESS.put("gold_ore", 2.4f);       // Block.java:2480 字面量（常量 2.5 被覆盖）
        R196_HARDNESS.put("iron_ore", 3.0f);
        R196_HARDNESS.put("coal_ore", 1.2f);       // Block.java:2482 字面量（常量 1.5 被覆盖）
        R196_HARDNESS.put("lapis_ore", 3.0f);      // Block.java:2487 字面量（常量 2.0 被覆盖）
        R196_HARDNESS.put("diamond_ore", 3.0f);    // Block.java:2522 字面量（常量 2.5 被覆盖）
        R196_HARDNESS.put("redstone_ore", 3.0f);   // Block.java:2539 字面量（常量 2.0 被覆盖）
        R196_HARDNESS.put("lit_redstone_ore", 3.0f);
        R196_HARDNESS.put("emerald_ore", 3.0f);    // Block.java:2594 字面量（常量 2.5 被覆盖）
        R196_HARDNESS.put("quartz_ore", 3.0f);     // Block.java:2618 字面量（常量 2.5 被覆盖）
        R196_HARDNESS.put("copper_ore", 2.5f);     // icpm 矿石（BlockHardness.oreCopper）
        R196_HARDNESS.put("silver_ore", 2.5f);
        R196_HARDNESS.put("mithril_ore", 3.5f);
        R196_HARDNESS.put("adamantium_ore", 4.0f);

        // —— 矿石块 / 金属块 ——
        R196_HARDNESS.put("lapis_block", 3.0f);    // Block.java:2488 字面量（常量 2.0 被覆盖）
        R196_HARDNESS.put("coal_block", 1.2f);     // Block.java:2626 字面量（常量 1.0 被覆盖）
        R196_HARDNESS.put("redstone_block", 5.0f); // Block.java:2617 字面量（常量 2.5 被覆盖）
        R196_HARDNESS.put("quartz_block", 0.8f);   // Block.java:2620 字面量

        // —— 石质建筑 ——
        R196_HARDNESS.put("brick_block", 2.0f);    // Block.java:2511 字面量（常量 1.5 被覆盖）
        R196_HARDNESS.put("stonebrick", 1.5f);     // Block.java:2563 字面量（常量 2.0 被覆盖）
        R196_HARDNESS.put("mossy_cobblestone", 2.0f);
        R196_HARDNESS.put("sandstone", 0.8f);      // Block.java:2490 字面量（常量 1.0 被覆盖）
        R196_HARDNESS.put("hardened_clay", 1.8f);  // Block.java:2628 字面量（常量 2.0 被覆盖）
        R196_HARDNESS.put("stained_hardened_clay", 1.8f); // Block.java:2627 字面量
        R196_HARDNESS.put("obsidian", 2.4f);       // Block.java:2515 字面量（常量 8.0 被覆盖）
        R196_HARDNESS.put("netherrack", 1.6f);     // Block.java:2553 字面量（常量 4.0 被覆盖）
        R196_HARDNESS.put("glowstone", 0.3f);      // Block.java:2555 字面量（常量 3.0 被覆盖）
        R196_HARDNESS.put("soul_sand", 0.5f);
        R196_HARDNESS.put("nether_brick", 2.0f);   // Block.java:2577 字面量（常量 4.0 被覆盖）
        R196_HARDNESS.put("nether_brick_fence", 2.0f);
        R196_HARDNESS.put("end_stone", 3.0f);      // Block.java:2586 字面量（常量=stone 被覆盖）
        R196_HARDNESS.put("glass", 2.0f);          // Block.java:2486 字面量（常量 0.1 被覆盖）
        R196_HARDNESS.put("glass_pane", 0.1f);     // Block.java:2567 字面量（常量 0.02 被覆盖）

        // —— 机械 / 红石 ——
        R196_HARDNESS.put("dispenser", 3.5f);      // Block.java:2489 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("dropper", 3.5f);        // Block.java:2623 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("furnace", 2.0f);        // Block.java:2527 字面量（常量 1.5 被覆盖）
        R196_HARDNESS.put("lit_furnace", 2.0f);
        R196_HARDNESS.put("hopper", 3.0f);         // Block.java:2619 字面量（常量=workbench 被覆盖）
        R196_HARDNESS.put("cauldron", 2.0f);       // Block.java:2583 字面量（常量=workbench 被覆盖）
        R196_HARDNESS.put("brewing_stand", 0.5f);
        R196_HARDNESS.put("enchanting_table", 2.4f);
        R196_HARDNESS.put("daylight_detector", 0.2f);
        R196_HARDNESS.put("redstone_lamp", 0.3f);  // Block.java:2588 字面量（常量 0.2 被覆盖）
        R196_HARDNESS.put("lit_redstone_lamp", 0.3f);
        R196_HARDNESS.put("mob_spawner", 3.0f);    // Block.java:2518 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("ender_chest", 22.5f);   // Block.java:2595 字面量
        R196_HARDNESS.put("dragon_egg", 3.0f);
        R196_HARDNESS.put("skull", 1.0f);          // Block.java:2609 字面量（常量 0.1 被覆盖）
        R196_HARDNESS.put("anvil", 1.6f);          // BlockHardness.workbench = planks*2 = 0.8*2
        R196_HARDNESS.put("iron_bars", 5.0f);      // Block.java:2566 字面量
        R196_HARDNESS.put("rail", 0.7f);           // Block.java:2532 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("golden_rail", 0.7f);
        R196_HARDNESS.put("detector_rail", 0.7f);
        R196_HARDNESS.put("activator_rail", 0.7f);
        R196_HARDNESS.put("lever", 0.5f);
        R196_HARDNESS.put("stone_pressure_plate", 0.5f);
        R196_HARDNESS.put("wooden_pressure_plate", 0.25f);
        R196_HARDNESS.put("light_weighted_pressure_plate", 0.5f);
        R196_HARDNESS.put("heavy_weighted_pressure_plate", 0.5f);
        R196_HARDNESS.put("stone_button", 0.5f);
        R196_HARDNESS.put("wooden_button", 0.25f);
        R196_HARDNESS.put("redstone_wire", 0.0f);
        R196_HARDNESS.put("redstone_torch", 0.0f);
        R196_HARDNESS.put("unlit_redstone_torch", 0.0f);
        R196_HARDNESS.put("unpowered_repeater", 0.0f);
        R196_HARDNESS.put("powered_repeater", 0.0f);
        R196_HARDNESS.put("unpowered_comparator", 0.0f);
        R196_HARDNESS.put("powered_comparator", 0.0f);

        // —— 木/植物类（Material.WOOD 但 R196 有特定值，须在分类前命中）——
        R196_HARDNESS.put("bookshelf", 1.5f);      // Block.java:2513 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("chest", 0.2f);          // Block.java:2520 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("trapped_chest", 0.2f);
        R196_HARDNESS.put("fence", 0.4f);          // Block.java:2551 字面量（常量 0.4 一致）
        R196_HARDNESS.put("fence_gate", 2.0f);     // Block.java:2572 字面量
        R196_HARDNESS.put("crafting_table", 1.6f); // BlockHardness.workbench = planks*2 = 1.6
        R196_HARDNESS.put("pumpkin", 0.6f);        // Block.java:2552 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("lit_pumpkin", 1.0f);    // Block.java:2557 字面量（常量 0.25 被覆盖）
        R196_HARDNESS.put("melon_block", 0.6f);     // Block.java:2568 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("cake", 0.5f);           // Block.java:2558 字面量（常量 0.05 被覆盖）
        R196_HARDNESS.put("bed", 0.2f);            // Block.java:2492 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("jukebox", 2.0f);        // Block.java:2550 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("noteblock", 0.8f);      // Block.java:2491 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("tnt", 1.0f);            // Block.java:2512 字面量（常量 0.0 被覆盖）
        R196_HARDNESS.put("web", 0.1f);
        R196_HARDNESS.put("sponge", 0.6f);         // Block.java:2485 字面量（常量 0.2 被覆盖）
        R196_HARDNESS.put("wool", 0.8f);           // Block.java:2501 字面量（常量 0.1 被覆盖）
        R196_HARDNESS.put("carpet", 0.1f);         // Block.java:2625 字面量（常量 0.2 被覆盖）
        R196_HARDNESS.put("clay", 0.8f);           // Block.java:2548 字面量（常量 1.0 被覆盖）
        R196_HARDNESS.put("farmland", 0.6f);       // Block.java:2526 字面量（常量 0.5 被覆盖）
        R196_HARDNESS.put("hay_block", 0.5f);      // Block.java:2624 字面量（常量 0.4 被覆盖）
        R196_HARDNESS.put("monster_egg", 0.75f);
        R196_HARDNESS.put("torch", 0.0f);
        R196_HARDNESS.put("fire", 0.0f);
    }

    private ICPMBlockHardness() {
    }

    /**
     * 返回某方块的 R196 硬度。无 R196 覆盖时返回 {@code -1f}（哨兵），调用方应回退到原版字段。
     */
    public static float get(World world, BlockPos pos, IBlockState state) {
        Block block = state.getBlock();

        // 液体交给原版（不可采，R196 的 water=100 在 1.12.2 无意义）
        if (block.getMaterial(state).isLiquid()) {
            return -1f;
        }

        ResourceLocation rl = Block.REGISTRY.getNameForObject(block);
        String path = rl != null ? rl.getPath() : "";

        // ① 精选真值表（R196 字面量 / 已解析常量）
        Float h = R196_HARDNESS.get(path);
        if (h != null) {
            return h;
        }

        // ② 材质分类（主树写法：处理 1.12.2 大量未逐一列出的木/叶/植物变体）
        Material mat = block.getMaterial(state);
        if (mat == Material.WOOD) {
            if (path.contains("log")) {
                return 1.2f;                       // R196 log = Material.wood.getFullBlockHardness()
            }
            if (path.contains("planks")) {
                return 0.8f;                       // R196 planks = wood*2/3
            }
            return 0.5f;                           // 其余木制品（梯/门/活板门/告示牌/阶梯/ slab）R196=0.5
        }
        if (mat == Material.LEAVES) {
            return 0.2f;
        }
        if (mat == Material.PLANTS || mat == Material.VINE || mat == Material.GRASS) {
            return 0.0f;                           // foliage：花/草/藤等 R196=0.0
        }

        // ③ 无覆盖 → 原版回退
        return -1f;
    }
}
