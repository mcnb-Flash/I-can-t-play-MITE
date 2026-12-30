package name.icpm.feature.cubic;

import net.minecraft.entity.Entity;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;

/**
 * R196 {@code EntityMagmaCube}（{@code EntityMagmaCube.java:1-190}）的 1.12.2 移植。
 *
 * <p>注意它<b>不</b>继承 {@code EntityGelatinousCube}——岩浆怪不溶解方块、不消化物品，
 * 只继承 {@link EntityCubic}。它的特征是：免疫一切非「水 / 雪球 / 石类工具 / 爆炸」伤害、
 * 自然防御 = 尺寸 × 2、自带发光、水里会嘶嘶冒汽并偶尔受伤。</p>
 */
public class EntityMiteMagmaCube extends EntityCubic
        implements name.icpm.feature.armor.ICPMNaturalDefense {

    private int ticksUntilNextFizzSound;

    public EntityMiteMagmaCube(World world) {
        super(world);
        // 1.12.2 的 isImmuneToFire() 是 final，不能覆写；字段本身可写
        this.isImmuneToFire = true;
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
    }

    @Override
    public boolean getCanSpawnHere() {
        return this.world.getDifficulty().getId() > 0
                && this.world.checkNoEntityCollision(this.getEntityBoundingBox())
                && this.world.getCollisionBoxes(this, this.getEntityBoundingBox()).isEmpty()
                && !this.world.containsAnyLiquid(this.getEntityBoundingBox());
    }

    /** R196 {@code getNaturalDefense}：尺寸 × 2，被 {@code ICPMArmorValueHooks} 读取。 */
    public float getNaturalDefenseBonus(DamageSource source) {
        if (source.isUnblockable()) {
            return 0.0F;
        }
        return (float) this.getSize() * 2.0F;
    }

    /** R196 {@code isImmuneTo}：只有水 / 雪球 / 石类工具 / 爆炸能伤到。 */
    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        if (source.isExplosion()) {
            return super.attackEntityFrom(source, amount);
        }
        if (source.isMagicDamage() && source.getTrueSource() == null) {
            // R196 里「水」是独立伤害源，1.12.2 用 DROWN / MAGIC 近似
            return super.attackEntityFrom(source, amount);
        }
        ItemStack weapon = source.getImmediateSource() instanceof net.minecraft.entity.EntityLivingBase
                ? ((net.minecraft.entity.EntityLivingBase) source.getImmediateSource()).getHeldItemMainhand()
                : ItemStack.EMPTY;
        if (!weapon.isEmpty() && weapon.getItem() instanceof ItemTool
                && ((ItemTool) weapon.getItem()).canHarvestBlock(net.minecraft.init.Blocks.STONE.getDefaultState())) {
            return super.attackEntityFrom(source, amount);
        }
        if (source.getTrueSource() instanceof net.minecraft.entity.projectile.EntitySnowball
                || source == DamageSource.DROWN) {
            return super.attackEntityFrom(source, amount);
        }
        return false;
    }

    @Override
    public int getBrightnessForRender() {
        return 0xF000F0;
    }

    @Override
    public float getBrightness() {
        return 1.0F;
    }

    @Override
    public EnumParticleTypes getSquishParticle() {
        return EnumParticleTypes.FLAME;
    }

    @Override
    public EntityCubic createInstance() {
        return new EntityMiteMagmaCube(this.world);
    }

    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
        if (this.getSize() > 1) {
            int count = this.rand.nextInt(4 + lootingModifier) - 2;
            for (int i = 0; i < count; ++i) {
                this.dropItem(Items.MAGMA_CREAM, 1);
            }
        }
    }

    @Override
    protected net.minecraft.util.ResourceLocation getLootTable() {
        return null;
    }

    @Override
    public boolean isBurning() {
        return false;
    }

    @Override
    public int getJumpDelay(Entity target) {
        if (target == null) {
            return this.rand.nextInt(81) + 40;
        }
        return 20;
    }

    @Override
    protected void alterSquishAmount() {
        this.squishAmount *= 0.9F;
    }

    /** R196 {@code jump()}：起跳初速随尺寸增加。 */
    @Override
    protected void jump() {
        this.motionY = 0.42D + (double) this.getSize() * 0.1D;
        this.isAirBorne = true;
    }

    /** R196 {@code fall(float)} 为空——岩浆怪不受摔落伤害。 */
    @Override
    public void fall(float distance, float damageMultiplier) {
    }

    @Override
    public int getAttackStrengthMultiplierForType() {
        return 2;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return this.getSize() > 1 ? SoundEvents.ENTITY_MAGMACUBE_HURT : SoundEvents.ENTITY_SMALL_MAGMACUBE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return this.getSize() > 1 ? SoundEvents.ENTITY_MAGMACUBE_DEATH : SoundEvents.ENTITY_SMALL_MAGMACUBE_DEATH;
    }

    @Override
    protected SoundEvent getJumpSound() {
        return this.getSize() > 1 ? SoundEvents.ENTITY_MAGMACUBE_JUMP : SoundEvents.ENTITY_SMALL_SLIME_JUMP;
    }

    @Override
    protected boolean makesSoundOnLand() {
        return true;
    }

    /** R196 {@code onLivingUpdate}：湿身时冒汽、嘶嘶声、偶尔被水烫伤。 */
    @Override
    public void onLivingUpdate() {
        if (this.world.isRemote && this.isWet()) {
            this.spawnSteamParticles(this.inWater ? 10 : 1);
        }
        if (!this.world.isRemote && this.isWet() && --this.ticksUntilNextFizzSound <= 0) {
            this.playSound(net.minecraft.init.SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.7F,
                    1.6F + (this.rand.nextFloat() - this.rand.nextFloat()) * 0.4F);
            this.ticksUntilNextFizzSound = this.rand.nextInt(7) + 2;
            if (this.rand.nextInt(this.inWater ? 4 : 16) == 0) {
                this.attackEntityFrom(DamageSource.DROWN, 1.0F);
            }
        }
        super.onLivingUpdate();
    }

    private void spawnSteamParticles(int count) {
        for (int i = 0; i < count; ++i) {
            this.world.spawnParticle(EnumParticleTypes.CLOUD,
                    this.posX + (this.rand.nextDouble() - 0.5D) * (double) this.width,
                    this.posY + this.rand.nextDouble() * (double) this.height,
                    this.posZ + (this.rand.nextDouble() - 0.5D) * (double) this.width,
                    0.0D, 0.0D, 0.0D);
        }
    }

    @Override
    public boolean slowsPlayerOnContact() {
        return false;
    }

    @Override
    public int getExperienceValue() {
        return this.getSize() * 3;
    }

    @Override
    public final boolean attacksAnimals() {
        return false;
    }

    @Override
    public final boolean attacksVillagers() {
        return false;
    }
}
