package name.icpm.feature.underworld;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Items;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

/**
 * 远古骨王（R196 {@code EntityAncientBoneLord extends EntityBoneLord}，1.12.2 移植）。
 *
 * <p>忠实移植 R196 覆写：
 *  - 属性（applyEntityAttributes）：followRange 40 / movementSpeed 0.27 / attackDamage 8 / maxHealth 24。
 *  - 装备：古金属武器（剑2 / 战斧1 / 战锤1，R196 非赛事全含）+ 古金属四件套（注册名 icpm:ancient_metal_*，
 *    已随 ICPMAdvancedMetals 生成）。
 *  - getExperienceValue：基类 ×2（EntityBoneLord 已是 ×3，故最终为原版骷髅经验 ×6，与 R196 链式 *3*2 一致）。
 *  - isAncientBoneLord() 返回 true → getTroopClass 返回 EntityLongdead（本次移植已实装），部下为长死者。
 */
public class EntityAncientBoneLord extends EntityBoneLord {

    public EntityAncientBoneLord(World world) {
        super(world);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.27D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(8.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(24.0D);
    }

    @Override
    public boolean isAncientBoneLord() {
        return true;
    }

    /**
     * R196 addRandomWeapon()：古金属剑(权重2) / 古金属战斧(权重1) / 古金属战锤(权重1)，非赛事全含。
     * 古金属物品注册名由 ICPMAdvancedMetals 按 Spec 自动生成（ancient_metal_sword / _battle_axe / _war_hammer）。
     */
    @Override
    protected ItemStack pickWeapon() {
        Item sword = getReg("ancient_metal_sword");
        if (sword == null) {
            return new ItemStack(Items.DIAMOND_SWORD);
        }
        int r = this.rand.nextInt(4); // 剑2 / 战斧1 / 战锤1
        if (r == 3) {
            Item wh = getReg("ancient_metal_war_hammer");
            if (wh != null) return new ItemStack(wh);
        } else if (r == 2) {
            Item ba = getReg("ancient_metal_battle_axe");
            if (ba != null) return new ItemStack(ba);
        }
        return new ItemStack(sword);
    }

    @Override
    protected void setEquipmentBasedOnDifficulty(net.minecraft.world.DifficultyInstance difficulty) {
        this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, this.pickWeapon());
        setIfPresent(EntityEquipmentSlot.FEET, "ancient_metal_boots");
        setIfPresent(EntityEquipmentSlot.LEGS, "ancient_metal_leggings");
        setIfPresent(EntityEquipmentSlot.CHEST, "ancient_metal_chestplate");
        setIfPresent(EntityEquipmentSlot.HEAD, "ancient_metal_helmet");
    }

    @Override
    public int getExperiencePoints(net.minecraft.entity.player.EntityPlayer player) {
        return super.getExperiencePoints(player) * 2;
    }
}
