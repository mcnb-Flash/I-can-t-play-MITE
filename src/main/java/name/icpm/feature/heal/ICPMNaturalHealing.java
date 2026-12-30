package name.icpm.feature.heal;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.EnumCreatureAttribute;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumParticleTypes;

/**
 * R196 生物通用自愈：非玩家生物每 1000 tick 回复最大生命的 10%。
 *
 * <p>判决源：
 * <ul>
 *   <li>{@code EntityLivingBase.java:1838-1841}（onLivingUpdate 开头）：
 *       <pre>
 * if (!worldObj.isRemote &amp;&amp; getTicksExistedWithOffset() % 1000 == 0
 *         &amp;&amp; !(this instanceof EntityPlayer) &amp;&amp; healsWithTime()) {
 *     healByPercentage(0.1f);
 * }</pre></li>
 *   <li>{@code Entity.java:353-355}：{@code getTicksExistedWithOffset() = ticksExisted + entityId * 47}。
 *       本机制的存在意义就是<b>用 entityId 打散</b>，否则全部生物会在同一 tick 集体回血。</li>
 *   <li>{@code EntityLivingBase.java:1814-1816}：{@code healsWithTime() = !isEntityUndead()}。</li>
 *   <li>{@code EntityLivingBase.java:2145-2154}：{@code healByPercentage} 只在 {@code 0 < health < max} 时生效，
 *       且走 {@code setHealth(..., check_limit=true)} 即上限是 maxHealth。</li>
 *   <li>{@code EntityLivingBase.java:660-662}：回血特效 {@code getHealFX()} 只在
 *       {@code isEntityBiologicallyAlive()} 时给 {@code heal}（心形粒子），否则 null。
 *       {@code NetClientHandler.java:1817-1818} 客户端 {@code spawnParticle(EnumParticle.heart)}。</li>
 * </ul>
 *
 * <p>覆写点（R196 全文只此三处，不得凭「看起来该回血」增删）：
 * {@code EntityEarthElemental:342-345} = true、{@code EntityFireElemental:166-169} = false、
 * {@code EntitySnowman:158-160} = false。其余全部走基类（亡灵不回血）。
 */
public final class ICPMNaturalHealing {

    /** R196 周期字面量。 */
    public static final int PERIOD_TICKS = 1000;
    /** R196 回血比例字面量（0.1f）。 */
    public static final float HEAL_FRACTION = 0.1F;
    /** R196 {@code entityId * 47}。 */
    public static final int ID_OFFSET_FACTOR = 47;

    private ICPMNaturalHealing() {
    }

    /** R196 {@code Entity.getTicksExistedWithOffset()}。 */
    public static int ticksExistedWithOffset(Entity entity) {
        return entity.ticksExisted + entity.getEntityId() * ID_OFFSET_FACTOR;
    }

    /**
     * R196 {@code isEntityBiologicallyAlive() = !isEntityUndead()}。
     *
     * <p>决定回血时要不要放心形粒子。注意它<b>不等于</b> {@code getCreatureAttribute()}：
     * R196 的土元素被显式覆写成「非生物」（{@code EntityEarthElemental.java:347-350}），
     * 所以它照常回血却不出粒子。
     */
    public static boolean isBiologicallyAlive(EntityLivingBase entity) {
        if (entity instanceof ICPMBiologicallyAlive) {
            return ((ICPMBiologicallyAlive) entity).isBiologicallyAlive();
        }
        return entity.getCreatureAttribute() != EnumCreatureAttribute.UNDEAD;
    }

    /** R196 {@code healsWithTime()}：基类是「非亡灵」。 */
    public static boolean healsWithTime(EntityLivingBase entity) {
        if (entity instanceof ICPMBiologicallyAlive) {
            return ((ICPMBiologicallyAlive) entity).healsWithTime();
        }
        return entity.getCreatureAttribute() != EnumCreatureAttribute.UNDEAD;
    }

    /** 由 {@code EntityLivingBase.onLivingUpdate} 的 HEAD 注入调用。 */
    public static void tick(EntityLivingBase entity) {
        if (entity.world == null || entity.world.isRemote) {
            return;
        }
        if (entity instanceof EntityPlayer) {
            return;
        }
        if (ticksExistedWithOffset(entity) % PERIOD_TICKS != 0) {
            return;
        }
        if (!healsWithTime(entity)) {
            return;
        }
        healByPercentage(entity, HEAL_FRACTION);
    }

    /**
     * R196 {@code EntityLivingBase.healByPercentage}。
     *
     * <p>三个细节全照抄：① 死的不回；② 血量为 0 或已满不回（所以不会「拉活尸体」也不会溢出）；
     * ③ 走 setHealth 的上限路径（1.12.2 的 {@code setHealth} 不 clamp，这里补上）。
     */
    public static void healByPercentage(EntityLivingBase entity, float percentage) {
        if (entity.isDead) {
            return;
        }
        float health = entity.getHealth();
        float maxHealth = entity.getMaxHealth();
        if (health <= 0.0F || health >= maxHealth) {
            return;
        }
        float healed = health + maxHealth * percentage;
        if (healed > maxHealth) {
            healed = maxHealth;
        }
        entity.setHealth(healed);
        // R196 onHealthRegained(getHealFX())：非生物不出粒子。
        if (isBiologicallyAlive(entity)) {
            spawnHealParticle(entity);
        }
    }

    /**
     * R196 {@code NetClientHandler:1817-1818}：{@code entity.spawnParticle(EnumParticle.heart, 0.0f)}。
     * 1.12.2 服务端 {@code World.spawnParticle} 自带附近玩家广播，等价。
     */
    private static void spawnHealParticle(EntityLivingBase entity) {
        entity.world.spawnParticle(EnumParticleTypes.HEART,
                entity.posX + ((float) entity.getRNG().nextFloat() * entity.width * 2.0F) - entity.width,
                entity.posY + 0.5D + ((float) entity.getRNG().nextFloat() * entity.height),
                entity.posZ + ((float) entity.getRNG().nextFloat() * entity.width * 2.0F) - entity.width,
                0.0D, 0.0D, 0.0D);
    }
}
