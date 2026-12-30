package name.icpm.feature.mob;

import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

import name.icpm.ICPM;

/**
 * R196 {@code EntityRevenant}（亡魂，1.12.2 移植）。
 *
 * <p>R196：{@code EntityRevenant extends EntityZombie}。maxHealth 30 / followRange 40 /
 * movementSpeed 0.26 / attackDamage 7；装备锈铁剑/战斧/战锤（按世界天数 10/20 解锁）+
 * 锈铁四件套；经验值 ×3；每 chunk 上限 1。</p>
 *
 * <p>锈铁物品注册名（rusted_iron_*）由 ICPMAdvancedMetals 按 R196 Spec 生成，本类直接取用；
 * 缺失时回退原版铁剑，不报错。</p>
 */
public class EntityRevenant extends EntityZombie {

    public EntityRevenant(World world) {
        super(world);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.26D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(7.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
    }

    /** R196 isRevenant()：亡魂标记。 */
    public boolean isRevenant() {
        return true;
    }

    /** R196 addRandomWeapon：锈铁剑(权重2) / 第10天起锈铁战斧(权重1) / 第20天起锈铁战锤(权重1)。 */
    protected ItemStack pickWeapon() {
        int day = this.getDayOfWorld();
        Item sword = getReg("rusted_iron_sword");
        if (sword == null) {
            return new ItemStack(net.minecraft.init.Items.IRON_SWORD);
        }
        if (day >= 20) {
            int r = this.rand.nextInt(4);
            if (r == 3) {
                Item wh = getReg("rusted_iron_war_hammer");
                if (wh != null) {
                    return new ItemStack(wh);
                }
            } else if (r == 2) {
                Item ba = getReg("rusted_iron_battle_axe");
                if (ba != null) {
                    return new ItemStack(ba);
                }
            }
            return new ItemStack(sword);
        } else if (day >= 10) {
            int r = this.rand.nextInt(3);
            if (r == 2) {
                Item ba = getReg("rusted_iron_battle_axe");
                if (ba != null) {
                    return new ItemStack(ba);
                }
            }
            return new ItemStack(sword);
        }
        return new ItemStack(sword);
    }

    /** R196 addRandomEquipment：锈铁武器 + 锈铁四件套。 */
    @Override
    protected void setEquipmentBasedOnDifficulty(DifficultyInstance difficulty) {
        this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, this.pickWeapon());
        setIfPresent(EntityEquipmentSlot.FEET, "rusted_iron_boots");
        setIfPresent(EntityEquipmentSlot.LEGS, "rusted_iron_leggings");
        setIfPresent(EntityEquipmentSlot.CHEST, "rusted_iron_chestplate");
        setIfPresent(EntityEquipmentSlot.HEAD, "rusted_iron_helmet");
    }

    protected void setIfPresent(EntityEquipmentSlot slot, String regName) {
        Item item = getReg(regName);
        if (item != null) {
            this.setItemStackToSlot(slot, new ItemStack(item));
        }
    }

    protected static Item getReg(String name) {
        return net.minecraft.item.Item.REGISTRY.getObject(new ResourceLocation(ICPM.MOD_ID, name));
    }

    /** R196 worldObj.getDayOfWorld() 算法：(worldTime+6000)/24000+1。 */
    protected int getDayOfWorld() {
        return (int) ((this.world.getWorldTime() + 6000L) / 24000L) + 1;
    }

    @Override
    public int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 3;
    }

    @Override
    public int getMaxSpawnedInChunk() {
        return 1;
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
    }

    /** 仅在地表维度（0）自然生成，避免污染地下世界。 */
    @Override
    public boolean getCanSpawnHere() {
        return super.getCanSpawnHere() && this.world.provider.getDimension() == 0;
    }
}
