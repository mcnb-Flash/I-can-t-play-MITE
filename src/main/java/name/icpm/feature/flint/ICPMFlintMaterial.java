package name.icpm.feature.flint;

import net.minecraft.item.Item;
import net.minecraftforge.common.util.EnumHelper;

/**
 * R196（MITE 1.6.4）燧石材质数值表 —— 1.12.2 端燧石工具/弓箭/钓竿的材料来源。
 *
 * <p>判决源：{@code E:/MITE R196空壳/.../src_deobf/net/minecraft/src/}
 * <ul>
 *   <li>{@code Material.flint}：min_harvest_level=2、rocky_mineral、requires_tool；</li>
 *   <li>{@code Material.getDamageVsEntity()}：flint = 1.0f；</li>
 *   <li>{@code ToolMaterialHarvestEfficiency.flint} = 1.25f；</li>
 *   <li>{@code EnumEquipmentMaterial.flint}：durability=1.0f、enchantability=0；</li>
 *   <li>工具耐久（R196 {@code ItemTool.getMultipliedDurability() = 400 × durability × N}，
 *       N：剑/匕首=2、斧/短斧=3、锹=1）→ 锹 400、斧/短斧 1200、剑/匕首 800。</li>
 * </ul>
 *
 * <p>注：1.12.2 的 MC 无原生燧石工具/钓竿，故全部自建；燧石是 MITE 的<b>最早工具层级</b>
 * （早于铜），对应贴图取自 MITE 1.6.4 原版材质包（由 sync_textures_164.py 同步，本批次生成占位图）。
 */
public final class ICPMFlintMaterial {

    /**
     * 燧石工具材料：挖掘等级 <b>1</b>、效率 1.25、伤害 1.0、附魔 0。
     * maxUses 由各工具子类 getMaxDamage 覆盖为 R196 精确值。
     * 注：R196 <b>根本没有燧石镐（pickaxe）</b>——镐序列最低是铜镐（pickaxeCopper）；
     * 燧石工具只有短斧/斧/锹/小刀（hatchetFlint/axeFlint/shovelFlint/knifeFlint）。
     * {@code Material.flint} 的 min_harvest_level=2，但工具有效等级
     * {@code ItemTool.getMaterialHarvestLevel()} 对非金属取 (值-1) → 燧石工具有效等级 = 1。
     * 故 1.12.2 端 ToolMaterial.harvestLevel 必须填 <b>1</b>（原误填 2 会让燧石工具被当成铁镐级、
     * 能挖石头，违背 R196：燧石有效等级仅为 1，挖不动石头门槛 2）。
     */
    public static final Item.ToolMaterial FLINT_TOOL =
            EnumHelper.addToolMaterial("icpm_flint", 1, 1, 1.25f, 1.0f, 0);

    /** R196 燧石工具精确耐久（覆盖 ToolMaterial 默认）。 */
    public static final int DUR_SWORD = 800, DUR_AXE = 1200, DUR_SHOVEL = 400, DUR_KNIFE = 800;

    /** R196 燧石钓竿耐久（flint 层级，与原版钓竿同量级）。 */
    public static final int DUR_FISHING_ROD = 64;

    private ICPMFlintMaterial() {
    }
}
