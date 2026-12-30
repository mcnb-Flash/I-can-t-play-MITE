package name.icpm.feature.underworld;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.monster.EntitySkeleton;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.MobEffects;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

import name.icpm.ICPM;

import java.util.List;

/**
 * 骨王（R196 {@code EntityBoneLord}，1.12.2 移植）。
 *
 * <p>R196 继承链：{@code EntityBoneLord extends EntitySkeleton}。本端同构
 * （{@code extends net.minecraft.entity.monster.EntitySkeleton}）。
 *
 * <p>忠实移植 R196 行为：
 *  - 属性（applyEntityAttributes）：followRange 40 / movementSpeed 0.26 / attackDamage 5 / maxHealth 20。
 *  - 装备（addRandomWeapon + addRandomEquipment）：锈铁武器 + 锈铁四件套（R196 原值）。
 *  - onLivingUpdate：每 20 tick，若目标是玩家且在 16 格内且可见，召唤 ≤6 个部下；
 *    并治疗、狂暴化（力量药水近似）附近骷髅。
 *  - getExperienceValue：基类 ×3；getMaxSpawnedInChunk：1。
 *
 * <p>平台取舍（记录口径，非跳过）：
 *  - 锈铁武器/盔甲（swordRustedIron、bootsRustedIron…）已在本次移植中实装
 *    （见 ICPMAdvancedMetals 的 rusted_iron Spec，数值取 R196 EnumEquipmentMaterial / ItemTool /
 *    ItemArmor / Material），骨王装备已严格按 R196 锈铁身份。
 *  - R196 的 {@code tryCreateNewLivingEntityCloseTo} 等 MITE 专属刷怪 API 在 1.12.2 不存在，
 *    以「骨王周围随机合法立足点生成骷髅」近似（见 trySummonTroop）。
 *  - R196 的 {@code setFrenziedByBoneLord}（MITE 狂暴）以力量 I 药水近似。
 *  - 赛事模式（Minecraft.isInTournamentMode）在 1.12.2 不存在，按非赛事处理。
 */
public class EntityBoneLord extends EntitySkeleton {

    /** 已召唤部下计数（R196 同名字段 num_troops_summoned）。 */
    private int num_troops_summoned = 0;

    public EntityBoneLord(World world) {
        super(world);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(40.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.26D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(5.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(20.0D);
    }

    /** R196 isBoneLord()：骨王标记（用于 nearby 循环跳过其他骨王）。 */
    public boolean isBoneLord() {
        return true;
    }

    /** R196 isAncientBoneLord()：默认 false，由 EntityAncientBoneLord 覆写为 true。 */
    public boolean isAncientBoneLord() {
        return false;
    }

    /** R196 worldObj.getDayOfWorld() 算法：(worldTime+6000)/24000+1。 */
    protected int getDayOfWorld() {
        return (int) ((this.world.getWorldTime() + 6000L) / 24000L) + 1;
    }

    /**
     * R196 addRandomWeapon()：锈铁剑(权重2) / 第10天起锈铁战斧(权重1) / 第20天起锈铁战锤(权重1)。
     * 赛事模式在 1.12.2 不存在，按非赛事处理（始终含战斧/战锤当其天数阈值满足）。
     * 锈铁物品注册名由 ICPMAdvancedMetals 按 Spec 自动生成（rusted_iron_sword / _battle_axe / _war_hammer）。
     * 子类 EntityAncientBoneLord 覆写为古金属武器。
     */
    protected ItemStack pickWeapon() {
        int day = this.getDayOfWorld();
        Item sword = getReg("rusted_iron_sword");
        if (sword == null) {
            return new ItemStack(Items.IRON_SWORD);
        }
        if (day >= 20) {
            int r = this.rand.nextInt(4); // 剑2 / 战斧1 / 战锤1
            if (r == 3) {
                Item wh = getReg("rusted_iron_war_hammer");
                if (wh != null) return new ItemStack(wh);
            } else if (r == 2) {
                Item ba = getReg("rusted_iron_battle_axe");
                if (ba != null) return new ItemStack(ba);
            }
            return new ItemStack(sword);
        } else if (day >= 10) {
            int r = this.rand.nextInt(3); // 剑2 / 战斧1
            if (r == 2) {
                Item ba = getReg("rusted_iron_battle_axe");
                if (ba != null) return new ItemStack(ba);
            }
            return new ItemStack(sword);
        }
        return new ItemStack(sword);
    }

    @Override
    protected void setEquipmentBasedOnDifficulty(net.minecraft.world.DifficultyInstance difficulty) {
        this.setItemStackToSlot(EntityEquipmentSlot.MAINHAND, this.pickWeapon());
        setIfPresent(EntityEquipmentSlot.FEET, "rusted_iron_boots");
        setIfPresent(EntityEquipmentSlot.LEGS, "rusted_iron_leggings");
        setIfPresent(EntityEquipmentSlot.CHEST, "rusted_iron_chestplate");
        setIfPresent(EntityEquipmentSlot.HEAD, "rusted_iron_helmet");
    }

    /** 按注册名取 ICPM 物品并装到槽位；物品缺失（未注册）时跳过，不报错。 */
    protected void setIfPresent(EntityEquipmentSlot slot, String regName) {
        Item item = getReg(regName);
        if (item != null) {
            this.setItemStackToSlot(slot, new ItemStack(item));
        }
    }

    /** 按注册名取 ICPM 物品（金属物品在注册事件期生成，实体装备在生成期取用，时序安全）。 */
    protected static Item getReg(String name) {
        return net.minecraft.item.Item.REGISTRY.getObject(new ResourceLocation(ICPM.MOD_ID, name));
    }

    @Override
    public void writeEntityToNBT(NBTTagCompound nbt) {
        super.writeEntityToNBT(nbt);
        if (this.num_troops_summoned > 0) {
            nbt.setByte("num_troops_summoned", (byte) this.num_troops_summoned);
        }
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound nbt) {
        super.readEntityFromNBT(nbt);
        this.num_troops_summoned = nbt.getByte("num_troops_summoned");
    }

    @Override
    public int getExperiencePoints(net.minecraft.entity.player.EntityPlayer player) {
        return super.getExperiencePoints(player) * 3;
    }

    @Override
    public int getMaxSpawnedInChunk() {
        return 1;
    }

    /**
     * R196 getTroopClass()：isAncientBoneLord() ? EntityLongdead : EntitySkeleton。
     * 本次移植已实装 EntityLongdead（地下世界专属怪物），古代骨王→长死者、普通骨王→骷髅。
     */
    public Class<? extends Entity> getTroopClass() {
        return this.isAncientBoneLord() ? EntityLongdead.class : EntitySkeleton.class;
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (this.world.isRemote) {
            return;
        }
        // R196：一旦目标是玩家，标记为不自然消失（防止被刷怪清理带走）
        if (!this.isNoDespawnRequired() && this.getAttackTarget() instanceof EntityPlayer) {
            this.enablePersistence();
        }
        if (this.ticksExisted % 20 == 0) {
            EntityLivingBase target = this.getAttackTarget();
            if (target != null) {
                if (target.isDead
                        || target.getHealth() <= 0.0F
                        || (double) this.getDistance(target) > 16.0D
                        || !this.canEntityBeSeen(target)) {
                    target = null;
                }
                if (target instanceof EntityPlayer && this.num_troops_summoned < 6
                        && this.rand.nextInt(8) < 7 - this.num_troops_summoned) {
                    this.num_troops_summoned += this.trySummonTroop((EntityPlayer) target);
                    if (this.num_troops_summoned < 6 && this.rand.nextBoolean()) {
                        this.num_troops_summoned += this.trySummonTroop((EntityPlayer) target);
                    }
                }
            }
            // R196：治疗 + 狂暴化附近骷髅（MITE 狂暴以力量 I 近似），并跟随骨王目标
            List<EntitySkeleton> nearby = this.world.getEntitiesWithinAABB(
                    EntitySkeleton.class, this.getEntityBoundingBox().grow(16.0D, 8.0D, 16.0D));
            for (EntitySkeleton sk : nearby) {
                if (sk == this || sk instanceof EntityBoneLord) {
                    continue;
                }
                if (!sk.canEntityBeSeen(this)) {
                    continue;
                }
                if (sk.getHealth() < sk.getMaxHealth()) {
                    sk.heal(1.0F);
                }
                sk.addPotionEffect(new PotionEffect(MobEffects.STRENGTH, 600, 0));
                if (this.getAttackTarget() != null) {
                    sk.setAttackTarget(this.getAttackTarget());
                }
            }
        }
    }

    /**
     * R196 trySummonTroop：在骨王周围 2..12 格内找一个合法立足点生成骷髅部下。
     * 近似自 MITE 的 tryCreateNewLivingEntityCloseTo + 视线/路径校验（1.12.2 无对应 API）。
     *
     * @return 成功召唤返回 1，否则 0（计入门 num_troops_summoned 上限 6）。
     */
    private int trySummonTroop(EntityPlayer target) {
        int bx = MathHelper.floor(this.posX);
        int by = MathHelper.floor(this.posY);
        int bz = MathHelper.floor(this.posZ);
        int maxAttempts = 48 - this.num_troops_summoned * 8;
        for (int attempt = 0; attempt < maxAttempts; ++attempt) {
            double ang = this.rand.nextDouble() * Math.PI * 2.0D;
            double r = 2.0D + this.rand.nextDouble() * 10.0D;
            int sx = bx + MathHelper.floor(Math.cos(ang) * r);
            int sz = bz + MathHelper.floor(Math.sin(ang) * r);
            // 向下找第一个非空气方块作为脚下方块
            int sy = by;
            while (sy > 1 && this.world.isAirBlock(new BlockPos(sx, sy, sz))) {
                --sy;
            }
            BlockPos foot = new BlockPos(sx, sy + 1, sz);
            // 头顶必须是空气，脚下必须是实心且不透水
            if (!this.world.isAirBlock(foot)) {
                continue;
            }
            IBlockState below = this.world.getBlockState(foot.down());
            if (below.getBlock().getMaterial(below).isLiquid()
                    || below.getBlock().getMaterial(below) == Material.AIR) {
                continue;
            }
            if (this.world.getClosestPlayer(sx, sy + 1, sz, 4.0D, false) != null) {
                continue;
            }
            EntitySkeleton sk = new EntitySkeleton(this.world);
            sk.setPosition((double) sx + 0.5D, (double) (sy + 1), (double) sz + 0.5D);
            if (!sk.canEntityBeSeen(target)) {
                continue;
            }
            sk.enablePersistence();
            sk.onInitialSpawn(this.world.getDifficultyForLocation(foot), null);
            this.world.spawnEntity(sk);
            sk.setAttackTarget(target);
            this.world.spawnParticle(EnumParticleTypes.CLOUD,
                    (double) sx + 0.5D, (double) (sy + 1.5D), (double) sz + 0.5D, 0.0D, 0.2D, 0.0D);
            return 1;
        }
        return 0;
    }
}
