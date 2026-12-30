package name.icpm.feature.copper;

import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraftforge.common.util.EnumHelper;

/**
 * R196（MITE 1.6.4）铜材质数值表 —— 1.12.2 端铜工具/护甲的材料来源。
 *
 * <p>判决源：{@code E:/MITE R196空壳/.../src_deobf/net/minecraft/src/}
 * <ul>
 *   <li>EnumEquipmentMaterial.copper(4.0f, 30, excellent) → 耐久系数 4.0、附魔性 30；</li>
 *   <li>ToolMaterialHarvestEfficiency.copper = 1.75f → 工具效率；</li>
 *   <li>Material.getDamageVsEntity() copper = 3.0f → 工具/护甲伤害加成；</li>
 *   <li>Material.java: copper 为金属(min_harvest_level=2) → 工具挖掘等级 2；</li>
 *   <li>ItemTool.getMultipliedDurability() = 4.0 × N × material.durability(4.0) × 100
 *       （N 见各工具类 getNumComponentsForDurability）：
 *       sword N=2→3200, pickaxe/axe N=3→4800, shovel N=1→1600, hoe N=2→3200；</li>
 *   <li>ItemArmor 铜(锁甲)护甲：getMaterialProtection()=7，锁甲版 −2 → 5/件；
 *       耐久 = N × 4.0 × 1.0(锁甲) → 头盔 N=5→20, 胸甲 N=8→32, 腿甲 N=7→28, 靴 N=4→16。</li>
 * </ul>
 *
 * <p>注：1.12.2 的 MC 无原生铜工具/护甲（铜是 1.21「铜器时代」才加入），
 * 故本端必须自建自定义铜工具/护甲类——与基于 1.21 的主树（用原版铜物品 + mixin 注入 MITE 属性）不同。
 */
public final class ICPMCopperMaterial {

    /** 铜工具材料（R196 数值见上）。maxUses 仅作材料默认，各工具子类用 getMaxDamage 覆盖为精确 R196 值。 */
    public static final Item.ToolMaterial COPPER_TOOL =
            EnumHelper.addToolMaterial("icpm_copper", 2, 4800, 1.75f, 3.0f, 30);

    /** 铜锁甲材料：贴图 copper_chainmail_*，减伤 5/件，附魔 30。耐久由各子类覆盖为精确 R196 值。 */
    public static final ItemArmor.ArmorMaterial COPPER_ARMOR =
            // 1.12.2 LayerArmorBase.getArmorResource 以 ':' 拆分 domain；
            // 不写 "icpm:" 会去 minecraft 域找贴图而静默变紫黑（javap -c 实证）。
            EnumHelper.addArmorMaterial("icpm_copper", "icpm:copper_chainmail", 1,
                    new int[]{5, 5, 5, 5}, 30, SoundEvents.ITEM_ARMOR_EQUIP_CHAIN, 0.0f);

    /**
     * 铜板甲材料（R196 {@code ItemArmor(id, Material.copper, slot, false)}）：
     * 贴图 copper_layer_*、{@code getMaterialProtection()}=7、附魔 30、非锁甲。
     * 耐久由各子类按 {@code getMultipliedDurability()} 覆盖为精确 R196 值。
     */
    public static final ItemArmor.ArmorMaterial COPPER_PLATE_ARMOR =
            EnumHelper.addArmorMaterial("icpm_copper_plate", "icpm:copper", 1,
                    new int[]{7, 7, 7, 7}, 30, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0.0f);

    /** R196 铜工具精确耐久（覆盖 ToolMaterial 默认）。 */
    public static final int DUR_SWORD = 3200, DUR_PICKAXE = 4800, DUR_AXE = 4800,
            DUR_SHOVEL = 1600, DUR_HOE = 3200;

    /** R196 铜锁甲精确耐久（覆盖 ArmorMaterial 默认；锁甲不 ×2）。 */
    public static final int DUR_HELMET = 20, DUR_CHEST = 32, DUR_LEGS = 28, DUR_BOOTS = 16;

    /**
     * R196 铜板甲精确耐久（{@code ItemArmor.getMultipliedDurability}：
     * {@code N × material.durability 4.0 × 2.0}）→ 头盔 5→40、胸甲 8→64、腿甲 7→56、靴 4→32。
     */
    public static final int DUR_PLATE_HELMET = 40, DUR_PLATE_CHEST = 64,
            DUR_PLATE_LEGS = 56, DUR_PLATE_BOOTS = 32;

    private ICPMCopperMaterial() {
    }
}
