package name.icpm.feature.mob.spider;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.monster.EntitySpider;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.init.Items;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.world.World;

import name.icpm.feature.mob.EntityWeb;

/**
 * R196 {@code EntityArachnid}（蜘蛛基类，1.12.2 移植）。
 *
 * <p>R196：{@code abstract class EntityArachnid extends EntityMob}，携带吐丝、爬墙、跳跃扑击、
 * 猎鸡、毒免、丝/蛛眼掉落等机制。本端为行为忠实，继承原版 {@link EntitySpider}
 * （其已自带爬墙 + 跳跃扑击 + 蛛形属性），再叠加 R196 的吐丝 / 猎鸡 / 毒免 / 掉落规则。</p>
 *
 * <p>忠实移植的 R196 数值（applyEntityAttributes）：maxHealth 12 / followRange 28 /
 * movementSpeed 1.0 / attackDamage 4.0。</p>
 *
 * <p>平台取舍：R196 用字段 num_webs 并经 NBT 持久化；1.12.2 的 {@code EntityLiving}
 * 的 writeEntityToNBT/readEntityFromNBT 为 final 不可覆写，故改用 {@link DataParameter}
 * 自动持久化 + 同步（等价效果，落点合法性校验见子类）。</p>
 */
public abstract class EntityArachnid extends EntitySpider {

    /** 持有吐丝数量（R196 num_webs），DataParameter 自动持久化与同步。 */
    private static final DataParameter<Byte> NUM_WEBS = EntityDataManager.createKey(EntityArachnid.class, DataSerializers.BYTE);

    public EntityArachnid(World world, float scaling) {
        super(world);
        this.setSize(1.4F * scaling, 0.9F * scaling);
        // R196：服务端初始化吐丝数量（洞穴蛛/恶魔蛛不减，其余 -1）。本端无洞穴蛛，恶魔蛛不减。
        if (world != null && !world.isRemote) {
            int webs = this.rand.nextInt(4);
            if (webs > 0 && !(this instanceof EntityDemonSpider)) {
                --webs;
            }
            this.setNumWebs(webs);
        }
        // R196：蜘蛛捕食鸡（findNonPlayerToAttack 返回 EntityChicken）。
        this.targetTasks.addTask(3, new EntityAINearestAttackableTarget(this, EntityChicken.class, true));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(NUM_WEBS, (byte) 0);
    }

    public int getNumWebs() {
        return this.dataManager.get(NUM_WEBS);
    }

    public void setNumWebs(int value) {
        this.dataManager.set(NUM_WEBS, (byte) value);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(12.0D);
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(28.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(1.0D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(4.0D);
    }

    @Override
    public void onLivingUpdate() {
        super.onLivingUpdate();
        if (this.world.isRemote) {
            return;
        }
        // R196：持有吐丝且周期到点、目标在 8 格内且可见 → 吐丝攻击。
        EntityLivingBase target = this.getAttackTarget();
        if (this.getNumWebs() > 0
                && this.ticksExisted % this.getTicksBetweenWebThrows() == 0
                && target != null
                && this.getDistance(target) <= 8.0D
                && this.canEntityBeSeen(target)) {
            this.attackEntityWithRangedAttack(target, 1.0F);
        }
    }

    public void attackEntityWithRangedAttack(EntityLivingBase target, float par2) {
        EntityWeb web = new EntityWeb(this.world, this);
        double dx = target.posX - this.posX;
        double dy = (target.posY + (double) target.getEyeHeight()) - 1.1D - web.posY;
        double dz = target.posZ - this.posZ;
        web.shoot(dx, dy, dz, 0.8F, 0.0F);
        if (this instanceof EntityDemonSpider || this.isBurning()) {
            web.burning = true;
        }
        this.world.spawnEntity(web);
        this.setNumWebs(this.getNumWebs() - 1);
    }

    public int getTicksBetweenWebThrows() {
        // R196：洞穴蛛/恶魔蛛 200，其余 500。
        if (this instanceof EntityDemonSpider) {
            return 200;
        }
        return 500;
    }

    @Override
    protected void dropFewItems(boolean recentlyHit, int looting) {
        if (recentlyHit) {
            int w = this.getNumWebs();
            while (w-- > 0) {
                this.dropItem(Items.STRING, 1);
            }
            if (this.rand.nextInt(3) == 0 || this.rand.nextInt(1 + looting) > 0) {
                this.dropItem(Items.SPIDER_EYE, 1);
            }
        }
    }

    @Override
    public boolean isPotionApplicable(net.minecraft.potion.PotionEffect effect) {
        // R196：蜘蛛免疫毒（isPotionApplicable 对 poison 返回 false）。
        return effect.getPotion() == net.minecraft.init.MobEffects.POISON
                ? false : super.isPotionApplicable(effect);
    }

    /** R196 peacefulDuringDay()：本端各具体蜘蛛均覆写为 false（日间亦主动攻击）。 */
    public boolean peacefulDuringDay() {
        return false;
    }

    /** R196 isBlackWidowSpider()：黑寡妇判定（用于命中毒效分支）。 */
    public boolean isBlackWidowSpider() {
        return false;
    }

    /** 仅在地表维度（0）自然生成，避免污染地下世界（R196 仅地表群系）。 */
    @Override
    public boolean getCanSpawnHere() {
        return super.getCanSpawnHere() && this.world.provider.getDimension() == 0;
    }
}
