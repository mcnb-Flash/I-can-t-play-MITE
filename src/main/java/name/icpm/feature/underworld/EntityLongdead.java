package name.icpm.feature.underworld;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.DamageSource;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import name.icpm.ICPM;
import name.icpm.feature.armor.ICPMNaturalDefense;

/**
 * 长死者（R196 {@code EntityLongdead extends EntitySkeleton}，1.12.2 移植）。
 *
 * <p>判决源 {@code EntityLongdead.java:12-58}（2026-11-10 按全文重校，修正了三处旧偏差）：
 * <ul>
 *   <li>{@code applyEntityAttributes}：followRange 40 / maxHealth <b>守卫 24 : 普通 12</b> /
 *       movementSpeed 0.29 / attackDamage <b>守卫 8 : 普通 6</b>（旧实现把守卫值整块漏了）；</li>
 *   <li>{@code addRandomWeapon}：{@code getSkeletonType()==2 ? swordAncientMetal : bowAncientMetal}
 *       —— <b>默认拿古金属弓</b>，只有 MITE 自带的 2 型骷髅才拿剑。旧注释写反了、代码固定给剑，
 *       导致守卫的「远程/近战换武器」根本不会触发，已改为古金属弓；</li>
 *   <li>{@code addRandomEquipment}：古金属<b>锁甲</b>四件套（第七批已注册
 *       {@code icpm:ancient_metal_chainmail_*}），旧实现用板甲近似，现按源码改用锁甲；</li>
 *   <li>{@code getNaturalDefense}：非穿甲时 <b>守卫 +2 : 普通 +1</b>，
 *       由 {@link ICPMNaturalDefense} 接口送进 {@code ICPMArmorValueHooks.getTotalProtection}
 *       （旧注释说本端无对应机制，第五批之后已经有接口了）；</li>
 *   <li>{@code getExperienceValue}：<b>守卫 ×5 : 普通 ×3</b>。</li>
 * </ul>
 *
 * <p><b>平台差异</b>：R196 构造器把 {@code equipmentDropChances[1..]} 全乘 0.25
 * （长死者几乎不掉装备）；1.12.2 的 {@code EntityLiving} 把这四个数组设为 private，
 * 无公开 setter，本端不改写掉落率，属平台缺表达手段（记录口径，非跳过）。
 * R196 {@code randomizeForMob} 的随机附魔/随机耐久同样未复刻（1.12.2 无等价一次性入口）。
 *
 * <p>用途：地下世界群系刷怪项（R196 longdead 40/1-2）、远古骨王的部下，
 * 以及 {@code SpawnerAnimals.java:112-113} 的 1/6 守卫替换（本批已接）。
 */
public class EntityLongdead extends EntitySkeleton implements ICPMNaturalDefense {

    public EntityLongdead(World world) {
        super(world);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH)
                .setBaseValue(this.isGuardian() ? 24.0D : 12.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.29D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE)
                .setBaseValue(this.isGuardian() ? 8.0D : 6.0D);
    }

    @Override
    protected void setEquipmentBasedOnDifficulty(net.minecraft.world.DifficultyInstance difficulty) {
        // R196 addRandomWeapon()：默认古金属弓；MITE 的 2 型骷髅本端无对应枚举，故恒用弓。
        Item bow = getReg("ancient_metal_bow");
        if (bow != null) {
            this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, new ItemStack(bow));
        }
        // R196 addRandomEquipment()：古金属锁甲（不是板甲）
        setIfPresent(EntityEquipmentSlot.HEAD, "ancient_metal_chainmail_helmet");
        setIfPresent(EntityEquipmentSlot.CHEST, "ancient_metal_chainmail_chestplate");
        setIfPresent(EntityEquipmentSlot.LEGS, "ancient_metal_chainmail_leggings");
        setIfPresent(EntityEquipmentSlot.FEET, "ancient_metal_chainmail_boots");
    }

    private void setIfPresent(EntityEquipmentSlot slot, String regName) {
        Item item = getReg(regName);
        if (item != null) {
            this.setItemStackToSlot(slot, new ItemStack(item));
        }
    }

    // 注意：1.12.2 EntitySkeleton 无 isLongdead()，故不标 @Override
    public boolean isLongdead() {
        return true;
    }

    /** R196 {@code EntityLongdead.java:52-54}。 */
    public boolean isGuardian() {
        return this instanceof EntityLongdeadGuardian;
    }

    /** R196 {@code EntityLongdead.java:43-47 getNaturalDefense}。 */
    @Override
    public float getNaturalDefenseBonus(DamageSource source) {
        if (source != null && (source.isUnblockable() || source.isDamageAbsolute())) {
            return 0.0F;   // bypassesMundaneArmor
        }
        return this.isGuardian() ? 2.0F : 1.0F;
    }

    @Override
    public int getExperiencePoints(net.minecraft.entity.player.EntityPlayer player) {
        return super.getExperiencePoints(player) * (this.isGuardian() ? 5 : 3);
    }

    /** 按注册名取 ICPM 物品（金属物品在注册事件期生成，实体装备在生成期取用，时序安全）。 */
    protected static Item getReg(String name) {
        return net.minecraft.item.Item.REGISTRY.getObject(new ResourceLocation(ICPM.MOD_ID, name));
    }
}
