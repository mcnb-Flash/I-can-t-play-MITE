package name.icpm.feature.arrow;

import java.util.List;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;

import name.icpm.ICPM;

/**
 * R196 {@code ItemArrow.java:20-113} 的 1.12.2 承载类。
 *
 * <p>继承原版 {@code ItemArrow} 是刻意选择：1.12.2 的弓、发射器、村民交易与
 * {@code IBehaviorDispenseItem} 都通过 {@code instanceof ItemArrow} 判定弹药，
 * 并调用 {@link #createArrow} 生成实体；因此 10 种箭无需改写原版弓的弹药识别即可完整生效。
 *
 * <p>逐条对照 R196：
 * <ul>
 *   <li>{@code :26-31} 构造时绑定箭头材料并设 {@code CreativeTabs.tabCombat}；</li>
 *   <li>{@code :34-44} {@code type_index} = 材料下标；</li>
 *   <li>{@code :46-75} {@code getChanceOfRecovery()}；</li>
 *   <li>{@code :85-95} {@code getMaterialDamageVsEntity()} /
 *       {@code getDamage() = 0.5 + materialDamage * 0.5}；</li>
 *   <li>{@code :97-107} 扩展提示三行：蓝色投掷伤害、银箭白色对亡灵额外伤害、灰色回收几率；</li>
 *   <li>{@code :109-112} 发射器行为：由原版 {@code DispenserBehaviorArrow} 调
 *       {@link #createArrow} 实现，且 {@code EntityMITEArrow.shotByDispenser} 置 true。</li>
 * </ul>
 */
public class ItemMITEArrow extends ItemArrow {

    private final ICPMArrows.Type type;

    ItemMITEArrow(ICPMArrows.Type type) {
        this.type = type;
        setRegistryName(ICPM.MOD_ID, type.getName() + "_arrow");
        setTranslationKey(type.getName() + "_arrow");
        setCreativeTab(ICPM.CREATIVE_TAB);
    }

    public ICPMArrows.Type getType() {
        return type;
    }

    /** R196 {@code ItemArrow.getArrowIndex()}。 */
    public int getArrowIndex() {
        return type.getIndex();
    }

    /** R196 {@code ItemArrow.getMaterialDamageVsEntity()}。 */
    public float getMaterialDamageVsEntity() {
        return type.getMaterialDamage();
    }

    /** R196 {@code ItemArrow.getChanceOfRecovery()}。 */
    public float getChanceOfRecovery() {
        return type.getChanceOfRecovery();
    }

    /** R196 {@code ItemArrow.getDamage()}。 */
    public float getDamage() {
        return type.getDamage();
    }

    /** R196 {@code ItemArrow.java:77-83}：按回收率把箭装进生物体内（1.12.2 无容器，保留判定接口）。 */
    public boolean addToEntityContainedItemsWithChance(java.util.Random rand, EntityLivingBase entity) {
        if (rand.nextFloat() < getChanceOfRecovery()) {
            return true;
        }
        return false;
    }

    @Override
    public EntityArrow createArrow(World worldIn, ItemStack stack, EntityLivingBase shooter) {
        if (shooter != null) {
            boolean launcherEnchanted = !shooter.getHeldItemMainhand().isEmpty()
                    && shooter.getHeldItemMainhand().isItemEnchanted();
            // R196 ItemBow.java:84 传入 fraction_pulled * 2.0f
            return new EntityMITEArrow(worldIn, shooter, type, 2.0F, launcherEnchanted);
        }
        // 发射器（DispenserBehaviorArrow）路径：位置和速度由调用方设置（R196 shot_by_dispenser=true）
        EntityMITEArrow arrow = new EntityMITEArrow(worldIn, type);
        arrow.setShotByDispenser(true);
        return arrow;
    }

    @Override
    public void addInformation(ItemStack stack, World worldIn, List<String> tooltip, ITooltipFlag flagIn) {
        if (flagIn.isAdvanced()) {
            tooltip.add("");
            tooltip.add(TextFormatting.BLUE
                    + new TextComponentTranslation("item.tooltip.missileDamage",
                            (int) getMaterialDamageVsEntity()).getFormattedText());
            if (type == ICPMArrows.Type.SILVER) {
                tooltip.add(TextFormatting.WHITE
                        + new TextComponentTranslation("item.tooltip.bonusVsUndead").getFormattedText());
            }
            tooltip.add(TextFormatting.GRAY
                    + new TextComponentTranslation("item.tooltip.missileRecovery",
                            (int) (getChanceOfRecovery() * 100.0F)).getFormattedText());
        }
        super.addInformation(stack, worldIn, tooltip, flagIn);
    }
}
