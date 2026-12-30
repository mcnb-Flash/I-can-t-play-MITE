package name.icpm.feature.mob.undead;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * R196 伤害源「特性」（aspect）判定的 1.12.2 等价实现。
 *
 * <p>R196 在 {@code EntityDamageSource} 构造里按攻击者手持物给伤害源打标记
 * （{@code EntityDamageSource.java:33-55}）：</p>
 * <ul>
 *   <li>{@code setSilverAspect()} —— 手持物材质为 {@code Material.silver}，或箭矢材质为银；</li>
 *   <li>{@code setMagicAspect()} —— 手持物带附魔、法术抛射物（{@code isMagical()}）、荆棘；</li>
 *   <li>{@code DamageSource.magic / indirectMagic / thorns} 恒带 magic aspect。</li>
 * </ul>
 *
 * <p>1.12.2 的 {@link DamageSource} 没有这套标记，本类按同一判据现场计算，供
 * {@code EntityWight} / {@code EntityShadow} 的「免疫」判定使用。</p>
 *
 * <p>平台取舍：R196 的银质箭矢（{@code item_arrow.hasMaterial(Material.silver)}）
 * 需要箭矢带材质，1.12.2 的 {@code EntityArrow} 只区分药箭/光灵箭，无材质字段；
 * 本端银箭尚未实现，故此处只覆盖「手持银质武器」这一路，箭矢分支按不存在处理。</p>
 */
public final class ICPMUndeadDamage {

    /** R196 {@code DamageSource.sunlight}：阳光直射伤害，无视一切抗性。 */
    public static final DamageSource SUNLIGHT = new DamageSource("icpm_sunlight")
            .setDamageBypassesArmor()
            .setMagicDamage();

    private ICPMUndeadDamage() {
    }

    /**
     * R196 {@code DamageSource.hasSilverAspect()}。
     *
     * <p>判据：即刻来源是箭 → 箭的材质（本端无银箭，恒 false）；
     * 否则取真正来源生物的手持物，注册名以 {@code silver_} 开头即视为银质。</p>
     */
    public static boolean hasSilverAspect(DamageSource source) {
        if (source == null) {
            return false;
        }
        Entity immediate = source.getImmediateSource();
        if (immediate instanceof EntityArrow) {
            return false;
        }
        Entity trueSource = source.getTrueSource();
        if (trueSource instanceof EntityLivingBase) {
            return isSilver(((EntityLivingBase) trueSource).getHeldItemMainhand());
        }
        return false;
    }

    /**
     * R196 {@code DamageSource.hasMagicAspect()}。
     *
     * <p>判据（{@code EntityDamageSource.java:33-55}）：伤害源本身为魔法类
     * （{@code DamageSource.magic / indirectMagic / thorns} 恒带标记），
     * 或攻击者手持物带附魔。</p>
     */
    public static boolean hasMagicAspect(DamageSource source) {
        if (source == null) {
            return false;
        }
        if (source.isMagicDamage()) {
            return true;
        }
        Entity trueSource = source.getTrueSource();
        if (trueSource instanceof EntityLivingBase) {
            ItemStack held = ((EntityLivingBase) trueSource).getHeldItemMainhand();
            return !held.isEmpty() && held.isItemEnchanted();
        }
        return false;
    }

    /** R196 {@code Material.silver}：本端以注册名前缀 {@code silver_} 表达。 */
    public static boolean isSilver(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ResourceLocation name = stack.getItem().getRegistryName();
        return name != null && name.getPath().startsWith("silver_");
    }

    /**
     * R196 {@code EntityLivingBase.getSilverArmorCoverage()}（{@code :1097-1114}）：
     * 逐件累加银甲的 {@code getCoverage() * getDamageFactor(stack, owner)}。
     *
     * <p>R196 {@code ItemArmor.getCoverage()}（{@code :350-356}）= 部件数 N / 24，
     * 链甲再除以 2；N 由 {@code ItemHelmet/Cuirass/Leggings/Boots} 分别给定 5/8/7/4
     * （与 {@code ICPMAdvancedMetals.ARMOR_DEFS} 一致）。本端银甲均非链甲，故不做 /2。</p>
     */
    public static float getSilverArmorCoverage(EntityLivingBase entity) {
        if (entity == null) {
            return 0.0F;
        }
        float coverage = 0.0F;
        coverage += pieceCoverage(entity, EntityEquipmentSlot.HEAD, 5);
        coverage += pieceCoverage(entity, EntityEquipmentSlot.CHEST, 8);
        coverage += pieceCoverage(entity, EntityEquipmentSlot.LEGS, 7);
        coverage += pieceCoverage(entity, EntityEquipmentSlot.FEET, 4);
        return coverage;
    }

    private static float pieceCoverage(EntityLivingBase entity, EntityEquipmentSlot slot, int components) {
        ItemStack stack = entity.getItemStackFromSlot(slot);
        if (!isSilver(stack)) {
            return 0.0F;
        }
        return ((float) components / 24.0F)
                * name.icpm.feature.armor.ICPMArmorValueHooks.getDamageFactor(stack, entity);
    }

    /** R196 {@code getResistanceToDrain() = getSilverArmorCoverage() * 0.5}。 */
    public static float getResistanceToDrain(EntityLivingBase entity) {
        return getSilverArmorCoverage(entity) * 0.5F;
    }

    /**
     * R196 {@code EntityLivingBase.getAmountAfterResistance(amount, resistance_type)}
     * （{@code :1136-1158}）。本端只用到类型 4（暗影抗性，{@code :1128-1130}
     * = 银甲覆盖率 × 0.5），其余类型在本端无对应机制。
     */
    public static float getAmountAfterResistance(EntityLivingBase entity, float amount, int resistanceType) {
        float resistance = 0.0F;
        if (resistanceType == 4) {
            resistance = getSilverArmorCoverage(entity) * 0.5F;
        }
        return amount * (1.0F - resistance);
    }

    /**
     * R196 {@code World.isInSunlight(x,y,z)}（{@code World.java:4882}）：
     * 白天 + 头顶可见天空 + 无降水。降水部分复用 R196 的 isPrecipitating 语义
     * （下雨/下雪都算，见 {@code ICPMPrecipitationHooks}）。
     */
    public static boolean isInSunlight(World world, double x, double y, double z) {
        if (world == null || !world.isDaytime()) {
            return false;
        }
        BlockPos pos = new BlockPos(x, y, z);
        if (!world.canSeeSky(pos)) {
            return false;
        }
        // 降水（雨/雪）遮挡阳光。isRainingAt 已被 ICPM 钩子改成 R196 的「血月全群系降雨」语义，
        // 但血月恒在夜间，与 isDaytime 互斥，故此处不会误判。
        return !world.isRainingAt(pos);
    }
}
