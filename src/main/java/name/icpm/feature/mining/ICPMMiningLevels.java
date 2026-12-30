package name.icpm.feature.mining;

import com.google.common.collect.ImmutableMap;
import net.minecraft.block.Block;
import net.minecraft.block.BlockLog;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.Map;

/**
 * R196 挖掘等级闸门（忠实移植，深度核实版）。
 *
 * <p>判决源（逐条 javap / 反编译核实，非猜测）：
 * <ul>
 *   <li>方块门槛 = {@code material.min_harvest_level + modifyMinHarvestLevel(delta)}
 *       （{@code Block.java:610} 默认=material 值；{@code Block.java:517} 叠加 delta；
 *        {@code BlockLog.java:28} 原木 = wood(0)+modifyMinHarvestLevel(1)=1；
 *        {@code BlockIce.java:24} 冰 = ice(0)+1=1；{@code BlockSandStone.java:36} 砂岩 = rock(2)-1=1）。</li>
 *   <li>工具有效等级 = {@code ItemTool.getMaterialHarvestLevel()}（{@code ItemTool.java:88-89}）：
 *       {@code mhl==0 ? 0 : (isMetal ? mhl : mhl-1)} —— 金属取原值，非金属取(值-1)。</li>
 *   <li>闸门 = {@code isEffectiveAgainstBlock}（{@code ItemTool.java:157}）：
 *       工具有效材质含方块材质 <b>且</b> 工具有效等级 &ge; 方块门槛。</li>
 * </ul>
 *
 * <p>R196 材质 min_harvest_level（{@code Material.java:642-661}，rocky/mineral 均为 pickaxe 类）：
 *   wood=0（原木经 BlockLog +1 delta = 1，需 axe），flint=2，stone=2，obsidian=3，rusted_iron=2，
 *   copper=2，silver=2，gold=2，iron=3，ancient_metal=3，mithril=4，adamantium=5，
 *   netherrack=2，quartz=2，emerald=3，diamond=4，redstone=2；
 *   glass / anvil / redstone_light / hardened_clay / lapis_lazuli / glowstone / 其余材质 = 0
 *   （无 setMinHarvestLevel 也无 setRequiresTool → 徒手可破）。
 *
 * <p>R196 工具有效等级（{@code ItemTool.java:88-89}，非金属取(值-1)、金属取原值）：
 *   wood=0，flint=1，stone=1，obsidian=2，rusted_iron=2，copper=2，silver=2，gold=1，
 *   iron=3，ancient_metal=3，mithril=3，adamantium=4，diamond=3，emerald=2，quartz=1，netherrack=1。
 *   —— <b>R196 根本没有燧石镐（pickaxe）！</b>镐序列最低是铜镐（pickaxeCopper）；
 *       燧石工具只有短斧/斧/锹/小刀（hatchetFlint/axeFlint/shovelFlint）。
 *       原木（门槛 1）需 flint(有效1)/铜(2)/铁(3)…级工具，木工具(0)挖不动；
 *       <b>石头（门槛 2）需铜镐(有效2)及以上，燧石工具(有效1)挖不动石头</b>。
 */
public final class ICPMMiningLevels {

    /**
     * 逐块绝对门槛覆写：registry name → R196 gate level（min_harvest_level）。
     * 工具类由 {@link #getMiteBlockToolClass} 推导（rocky/mineral→pickaxe，wood→axe，dirt/sand→shovel）。
     */
    private static final Map<String, Integer> BLOCK_OVERRIDE_LEVEL = ImmutableMap.<String, Integer>builder()
            // 不可破坏（R196 bedrock 不可破；1.12.2 用超高门槛模拟，原版 bedrock 本就不可破）
            .put("minecraft:bedrock", 100)
            // 矿石（R196 BlockOre 逐矿传入的 min_harvest_level；铁/煤/青金石/石英/铜/银 矿均为 2，已由 ROCK 默认覆盖）
            .put("minecraft:diamond_ore", 4)           // R196 oreDiamond 传 4
            .put("minecraft:emerald_ore", 3)           // R196 oreEmerald 传 3
            .put("minecraft:obsidian", 3)              // obsidian 材质=3（覆盖 ROCK 默认 2）
            // 冰（BlockIce modifyMinHarvestLevel(+1)，材质 ICE=0 → 1；材质 ICE 视为 pickaxe 类）
            .put("minecraft:ice", 1)
            .put("minecraft:packed_ice", 1)
            // 砂岩（BlockSandStone modifyMinHarvestLevel(-1)，rocky 默认 2 → 1）
            .put("minecraft:sandstone", 1)
            .put("minecraft:red_sandstone", 1)
            // 存储块（R196 BlockOreStorage = 材质 min_harvest_level + 1）
            .put("minecraft:gold_block", 3)            // gold 材质 2 +1
            .put("minecraft:iron_block", 4)            // iron 材质 3 +1
            .put("minecraft:diamond_block", 5)         // diamond 材质 4 +1
            .put("minecraft:emerald_block", 4)         // emerald 材质 3 +1
            .put("minecraft:lapis_block", 0)           // lapis_lazuli 材质=0（无 setMinHarvestLevel）→ 徒手可破
            .put("minecraft:redstone_block", 2)        // redstone 材质 2
            .put("minecraft:coal_block", 0)            // coal 材质=0（无 setMinHarvestLevel）→ 徒手可破
            .put("minecraft:netherrack", 2)            // netherrack 材质 2
            .put("minecraft:nether_brick", 2)          // ROCK 材质 2
            // ICPM 自建 MITE 矿石 / 存储块（R196 金属材质等级；存储块=材质 min +1）
            .put("icpm:copper_ore", 2)
            .put("icpm:copper_block", 3)               // copper 材质 2 +1
            .put("icpm:silver_ore", 2)
            .put("icpm:silver_block", 3)               // silver 材质 2 +1
            .put("icpm:mithril_ore", 3)                // mithril 材质 4，但 R196 oreMithril 传入 3
            .put("icpm:mithril_block", 5)              // mithril 材质 4 +1
            .put("icpm:adamantium_ore", 4)             // adamantium 材质 5，但 R196 oreAdamantium 传入 4
            .put("icpm:adamantium_block", 6)           // adamantium 材质 5 +1
            .put("icpm:ancient_metal_block", 4)        // ancient_metal 材质 3 +1
            .build();

    private ICPMMiningLevels() {
    }

    /** R196 方块门槛（gate level）：0 = 徒手可破（无闸门）。 */
    public static int getMiteBlockHarvestLevel(Block block) {
        Integer ov = BLOCK_OVERRIDE_LEVEL.get(registryName(block));
        if (ov != null) {
            return ov;
        }
        Material mat = block.getDefaultState().getMaterial();
        if (mat == Material.ROCK) {
            return 2;                                  // stone 材质=2（覆盖全部石/矿/砂岩基类）
        }
        if (mat == Material.IRON) {
            return 3;                                  // iron 材质=3
        }
        if (mat == Material.WOOD) {
            return block instanceof BlockLog ? 1 : 0;  // 原木 modifyMinHarvestLevel(+1)=1；木板/工作台保持 0（徒手可破）
        }
        return 0;                                     // 玻璃/沙/土/叶/雪/织物…均为 0
    }

    /** R196 方块所需工具类（axe / pickaxe / null）。null = 不强制工具（徒手可破）。
     *  仅对真正有闸门（等级&gt;0）的方块有意义：rocky/mineral(含冰)→pickaxe，wood(原木)→axe。
     *  其余（土/沙/雪/玻璃/叶等）等级均为 0，无闸门，手持任何工具按原生 getDestroySpeed 计速。 */
    public static String getMiteBlockToolClass(Block block) {
        IBlockState state = block.getDefaultState();
        String vanilla = block.getHarvestTool(state);   // 原版已对 石=pickaxe / 木=axe 设好
        if (vanilla != null) {
            return vanilla;
        }
        Material mat = state.getMaterial();
        if (mat == Material.ROCK || mat == Material.IRON || mat == Material.ICE) {
            return "pickaxe";
        }
        if (mat == Material.WOOD || mat == Material.LEAVES || mat == Material.PLANTS
                || mat == Material.VINE || mat == Material.CACTUS) {
            return "axe";
        }
        return null;
    }

    private static String registryName(Block block) {
        return block.getRegistryName() == null ? "" : block.getRegistryName().toString();
    }

    /**
     * preInit：把每个 gated 方块（门槛&gt;0）的 harvestTool+harvestLevel 设为 R196 值，
     * 使 vanilla / 其他模组 / 创造栏也看到一致的 R196 挖掘门槛。门槛=0 的方块保持原生行为。
     */
    public static void applyMiteHarvestLevels() {
        for (Block block : ForgeRegistries.BLOCKS.getValues()) {
            int level = getMiteBlockHarvestLevel(block);
            if (level <= 0) {
                continue;
            }
            String toolClass = getMiteBlockToolClass(block);
            if (toolClass == null) {
                toolClass = "pickaxe"; // 兜底：rocky 材质强制 pickaxe
            }
            block.setHarvestLevel(toolClass, level);
        }
    }
}
