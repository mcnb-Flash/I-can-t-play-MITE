package name.icpm.feature.livestock;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.attributes.AttributeModifier;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityTameable;
import net.minecraft.entity.passive.EntityWolf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.DamageSource;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;

/**
 * R196 的"受惊 / 记仇 / 逃跑"三件套。
 *
 * <p>判决源：
 * <ul>
 *   <li>{@code EntityLivingBase.java:122-126}（字段）、{@code :424-427 / :461-469}（NBT）、
 *       {@code :1681-1708}（{@code tryReinstateLastHarmingEntityFromDisk / onUpdate_} 倒计时）、
 *       {@code :2239-2280}（{@code setLastHarmingEntity / isBadlyWounded / fleesWhenBadlyWounded /
 *       considerFleeing / considerStopFleeing}）；</li>
 *   <li>{@code EntityLiving.java:102, 370, 421}（{@code spooked_until}）、{@code :195-205}
 *       （{@code makeLivingSound} 受惊时改播受伤声）、{@code :1327-1334 isSpooked}、
 *       {@code :1240-1267 warnPeersOfAttacker}、{@code :1365-1372 canPathTo}；</li>
 *   <li>{@code EntityAnimal.java:151-172}（{@code attackEntityFrom} 负效果分支）；</li>
 *   <li>{@code EntityLivestock.java:296-307}（受惊传染）、{@code :364-382}（牲畜版撤离判定）；</li>
 *   <li>{@code EntityHorse.java:1367-1391}（马版撤离判定，32/40 与牲畜同）；</li>
 *   <li>{@code EntityWolf.java:601-604}（{@code onFleeing}：清敌对 + 清目标）；</li>
 *   <li>{@code EntityCreature.java:30-35, 56-80}（{@code fleeingTick} 与移速修正
 *       {@code E199AD21-BA8A-4C53-8D13-6182D5C69D3A}）。</li>
 * </ul>
 *
 * <p><b>承载</b>：1.12.2 不能给 {@code EntityLivingBase} 加字段，状态改挂
 * {@code entity.getEntityData()} 的持久子标签 {@code ICPM_Spook}（Forge 会随存档保存，
 * 等价于 R196 在 {@code writeEntityToNBT/readEntityFromNBT} 里写的那几个键，键名保持一致）。
 * 运行期缓存的"最近伤害者实体"引用放 {@link #LAST_HARMING}（弱键），实体重载后按 UUID
 * 每 10 tick 在 32×8×32 内找回，与 R196 {@code getNearbyEntityByUniqueID} 同构。
 *
 * <p>本类只对 {@link EntityAnimal} 生效 —— 1.12.2 侧受惊/逃跑系统只接到动物（牛/羊/猪/鸡/马/狼），
 * 其余生物不消费这些状态。
 */
public final class ICPMSpook {

    private static final String TAG_ROOT = "ICPM_Spook";
    private static final String TAG_UUID = "last_harming_entity_unique_id";
    private static final String TAG_COUNTDOWN = "last_harming_entity_memory_countdown";
    private static final String TAG_DECIDED = "has_decided_to_flee";
    private static final String TAG_FLEEING = "fleeing";
    private static final String TAG_FLEEING_TICK = "fleeing_tick";
    private static final String TAG_SPOOKED_UNTIL = "spooked_until";
    private static final String TAG_SPOOKED_BY_OTHER = "has_been_spooked_by_other_animal";

    /** R196 {@code EntityCreature.field_110179_h}。 */
    public static final UUID FLEE_SPEED_UUID = UUID.fromString("E199AD21-BA8A-4C53-8D13-6182D5C69D3A");

    /** R196 {@code EntityCreature.field_110181_i = new AttributeModifier(..., 2.0, 2).setSaved(false)}。 */
    public static final AttributeModifier FLEE_SPEED_MODIFIER =
            new AttributeModifier(FLEE_SPEED_UUID, "Fleeing speed bonus", 2.0D, 2).setSaved(false);

    /** R196 {@code setLastHarmingEntity}: {@code 900 + rand.nextInt(200)}。 */
    private static final int MEMORY_BASE = 900;
    private static final int MEMORY_JITTER = 200;

    /** 内存中的"最近伤害者"引用；对应 R196 的 {@code last_harming_entity} 字段。 */
    private static final Map<EntityAnimal, Entity> LAST_HARMING =
            Collections.synchronizedMap(new WeakHashMap<EntityAnimal, Entity>());

    /** 爆炸实例 → 构造时的原点与尺寸，供 {@code doExplosionA} 尾部受惊结算使用。 */
    private static final Map<Explosion, ExplosionOrigin> EXPLOSION_ORIGINS =
            Collections.synchronizedMap(new WeakHashMap<Explosion, ExplosionOrigin>());

    private static final class ExplosionOrigin {
        final World world;
        final double x;
        final double y;
        final double z;
        final float size;

        ExplosionOrigin(World world, double x, double y, double z, float size) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.size = size;
        }
    }

    private ICPMSpook() {
    }

    /**
     * 记录爆炸构造参数（{@code world/x/y/z/size}）。
     *
     * <p><b>为什么不直接 {@code @Shadow} 字段</b>：生产环境（1.12.2 Forge 2847）里
     * {@code Explosion.field_77287_j} 等字段不是 private，Mixin 的
     * {@code Non-private field cannot be aliased} 会直接让 {@code Explosion} 类加载失败；
     * 而 {@code @Shadow} 字段的生产查找走 RemapperChain、不读 refmap，去掉别名也必炸。
     * 改在构造器 RETURN 捕参存表，{@code doExplosionA} RETURN 用 {@code this} 查表，完全不碰字段。
     */
    public static void rememberExplosion(Explosion explosion, World world, double x, double y,
                                         double z, float size) {
        if (explosion == null || world == null) {
            return;
        }
        EXPLOSION_ORIGINS.put(explosion, new ExplosionOrigin(world, x, y, z, size));
    }

    /**
     * R196 {@code Explosion.java:188-201}：爆炸后把范围内的牲畜全部受惊。
     *
     * <p>范围按 R196 的实体尺寸算：{@code effective = size * 4}，
     * {@code min = pos - (effective - 1) * 4}、{@code max = pos + (effective + 1) * 4}（上下界不对称照抄）。
     */
    public static void spookLivestockInExplosion(Explosion explosion) {
        ExplosionOrigin origin = EXPLOSION_ORIGINS.remove(explosion);
        if (origin == null || origin.world.isRemote) {
            return;
        }
        World world = origin.world;
        float effectiveSize = origin.size * 4.0F;
        double minX = origin.x - ((double) effectiveSize - 1.0D) * 4.0D;
        double maxX = origin.x + ((double) effectiveSize + 1.0D) * 4.0D;
        double minY = origin.y - ((double) effectiveSize - 1.0D) * 4.0D;
        double maxY = origin.y + ((double) effectiveSize + 1.0D) * 4.0D;
        double minZ = origin.z - ((double) effectiveSize - 1.0D) * 4.0D;
        double maxZ = origin.z + ((double) effectiveSize + 1.0D) * 4.0D;
        List<EntityAnimal> nearby = world.getEntitiesWithinAABB(EntityAnimal.class,
                new AxisAlignedBB(minX, minY, minZ, maxX, maxY, maxZ));
        for (EntityAnimal animal : nearby) {
            if (animal.isDead || !ICPMLivestock.isLivestock(animal)) {
                continue;
            }
            spook(animal);
        }
    }

    private static NBTTagCompound data(EntityAnimal animal) {
        NBTTagCompound root = animal.getEntityData();
        if (root.getTagId(TAG_ROOT) != 10) {
            root.setTag(TAG_ROOT, new NBTTagCompound());
        }
        return root.getCompoundTag(TAG_ROOT);
    }

    // ------------------------------------------------------------------ 最近伤害者

    /** R196 {@code setLastHarmingEntity}：存实体 + 记 {@code 900+rand(200)} tick 的记忆倒计时。 */
    public static void setLastHarmingEntity(EntityAnimal animal, @Nullable Entity entity) {
        NBTTagCompound tag = data(animal);
        if (entity == null) {
            LAST_HARMING.remove(animal);
            tag.setString(TAG_UUID, "");
            tag.setInteger(TAG_COUNTDOWN, 0);
            return;
        }
        LAST_HARMING.put(animal, entity);
        tag.setString(TAG_UUID, entity.getUniqueID().toString());
        tag.setInteger(TAG_COUNTDOWN, MEMORY_BASE + animal.getRNG().nextInt(MEMORY_JITTER));
    }

    @Nullable
    public static Entity getLastHarmingEntity(EntityAnimal animal) {
        return LAST_HARMING.get(animal);
    }

    public static int getLastHarmingEntityMemoryCountdown(EntityAnimal animal) {
        return data(animal).getInteger(TAG_COUNTDOWN);
    }

    /** R196 {@code Entity.getNearbyEntityByUniqueID}：32×8×32 内按 UUID 找实体。 */
    @Nullable
    private static Entity getNearbyEntityByUniqueID(EntityAnimal animal, String uuid) {
        if (uuid == null || uuid.isEmpty()) {
            return null;
        }
        AxisAlignedBB box = animal.getEntityBoundingBox().expand(32.0D, 8.0D, 32.0D);
        for (Entity entity : animal.world.getEntitiesWithinAABBExcludingEntity(animal, box)) {
            if (entity.getUniqueID().toString().equals(uuid)) {
                return entity;
            }
        }
        return null;
    }

    /** R196 {@code tryReinstateLastHarmingEntityFromDisk}：每 10 tick 按存档 UUID 找回实体。 */
    private static void tryReinstateLastHarmingEntity(EntityAnimal animal) {
        if (animal.world.isRemote || getLastHarmingEntity(animal) != null || animal.ticksExisted % 10 != 0) {
            return;
        }
        String uuid = data(animal).getString(TAG_UUID);
        if (uuid.isEmpty()) {
            return;
        }
        Entity found = getNearbyEntityByUniqueID(animal, uuid);
        if (found != null) {
            LAST_HARMING.put(animal, found);
        }
    }

    // ------------------------------------------------------------------ 受惊

    /** R196 {@code EntityLivestock:303 / Explosion:199}：{@code totalTime + 400 + rand(400)}。 */
    public static void spook(EntityAnimal animal) {
        if (animal.world.isRemote) {
            return;
        }
        data(animal).setLong(TAG_SPOOKED_UNTIL,
                animal.world.getTotalWorldTime() + 400L + (long) animal.world.rand.nextInt(400));
    }

    public static void setSpookedUntil(EntityAnimal animal, long until) {
        data(animal).setLong(TAG_SPOOKED_UNTIL, until);
    }

    public static long getSpookedUntil(EntityAnimal animal) {
        return data(animal).getLong(TAG_SPOOKED_UNTIL);
    }

    /** R196 {@code EntityLiving.isSpooked}：未到期即受惊，过期时顺手把值清零。 */
    public static boolean isSpooked(EntityAnimal animal) {
        long until = data(animal).getLong(TAG_SPOOKED_UNTIL);
        boolean spooked = until > animal.world.getTotalWorldTime();
        if (!spooked && until != 0L) {
            data(animal).setLong(TAG_SPOOKED_UNTIL, 0L);
        }
        return spooked;
    }

    public static boolean hasBeenSpookedByOtherAnimal(EntityAnimal animal) {
        return data(animal).getBoolean(TAG_SPOOKED_BY_OTHER);
    }

    public static void setHasBeenSpookedByOtherAnimal(EntityAnimal animal, boolean value) {
        data(animal).setBoolean(TAG_SPOOKED_BY_OTHER, value);
    }

    // ------------------------------------------------------------------ 逃跑标记

    public static boolean hasDecidedToFlee(EntityAnimal animal) {
        return data(animal).getBoolean(TAG_DECIDED);
    }

    public static void setHasDecidedToFlee(EntityAnimal animal, boolean value) {
        data(animal).setBoolean(TAG_DECIDED, value);
    }

    public static boolean isFleeing(EntityAnimal animal) {
        return data(animal).getBoolean(TAG_FLEEING);
    }

    public static void setFleeing(EntityAnimal animal, boolean value) {
        data(animal).setBoolean(TAG_FLEEING, value);
    }

    public static int getFleeingTick(EntityAnimal animal) {
        return data(animal).getInteger(TAG_FLEEING_TICK);
    }

    public static void setFleeingTick(EntityAnimal animal, int value) {
        data(animal).setInteger(TAG_FLEEING_TICK, value);
    }

    // ------------------------------------------------------------------ 判定

    /** R196 {@code EntityLivingBase.isBadlyWounded}：血量低于 20%。 */
    public static boolean isBadlyWounded(EntityLivingBase living) {
        return living.getHealth() / living.getMaxHealth() < 0.2F;
    }

    /** R196 {@code EntityLivingBase.fleesWhenBadlyWounded}：基类 true，全书无覆写（grep 实证）。 */
    public static boolean fleesWhenBadlyWounded(EntityLivingBase living) {
        return true;
    }

    /** 距离公式照抄 R196 {@code Entity.getDistanceToEntity}（pos 三点直算，不含碰撞箱）。 */
    private static float distanceTo(Entity a, Entity b) {
        float dx = (float) (a.posX - b.posX);
        float dy = (float) (a.posY - b.posY);
        float dz = (float) (a.posZ - b.posZ);
        return MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** 牲畜（牛/羊/猪/鸡）与马用"只看距离"的覆盖版；其余动物用基类版本。 */
    public static boolean usesDistanceFlee(EntityAnimal animal) {
        return animal instanceof EntityHorse || ICPMLivestock.isLivestock(animal);
    }

    /**
     * R196 {@code considerFleeing}。
     *
     * <p>牲畜/马（{@code EntityLivestock:364-368}、{@code EntityHorse:1367-1374}）：
     * 只要记得伤害者且距离 &lt; 32 就决定逃跑；
     * 基类（{@code EntityLivingBase:2261-2264}）：非亡灵、濒死（&lt;20%）、距离 ≤32 时各 50%。
     */
    public static boolean considerFleeing(EntityAnimal animal) {
        Entity last = getLastHarmingEntity(animal);
        boolean decided;
        if (usesDistanceFlee(animal)) {
            decided = last != null && distanceTo(animal, last) < 32.0F;
        } else {
            boolean candidate = last != null
                    && !animal.isEntityUndead()
                    && fleesWhenBadlyWounded(animal)
                    && isBadlyWounded(animal)
                    && distanceTo(animal, last) <= 32.0F;
            decided = candidate && animal.getRNG().nextInt(2) == 0;
        }
        setHasDecidedToFlee(animal, decided);
        return decided;
    }

    /**
     * R196 {@code considerStopFleeing}。
     *
     * <p>牲畜/马：忘了伤害者 → 清两个标记并返回 true；超过 40 → 只清 fleeing 返回 true；否则 false。
     * 基类：不再濒死/忘了伤害者 → 清两个标记并返回 true；超过 40 同理。
     */
    public static boolean considerStopFleeing(EntityAnimal animal) {
        Entity last = getLastHarmingEntity(animal);
        if (usesDistanceFlee(animal)) {
            if (last == null) {
                setHasDecidedToFlee(animal, false);
                setFleeing(animal, false);
                return true;
            }
            if (distanceTo(animal, last) > 40.0F) {
                setFleeing(animal, false);
                return true;
            }
            return false;
        }
        if (last == null || !fleesWhenBadlyWounded(animal) || !isBadlyWounded(animal)) {
            setHasDecidedToFlee(animal, false);
            setFleeing(animal, false);
            return true;
        }
        if (distanceTo(animal, last) > 40.0F) {
            setFleeing(animal, false);
            return true;
        }
        return false;
    }

    /** R196 {@code onFleeing}：基类空实现；狼清敌对与目标。 */
    public static void onFleeing(EntityAnimal animal) {
        if (animal instanceof EntityWolf) {
            EntityWolf wolf = (EntityWolf) animal;
            // R196 setHostileToPlayers(false) 在 1.12.2 对应愤怒位
            wolf.setAngry(false);
            wolf.setAttackTarget(null);
        }
    }

    // ------------------------------------------------------------------ 受伤分支

    /**
     * R196 {@code EntityLivingBase.attackEntityFrom}（负责实体为生物时记仇 + {@code considerFleeing}）
     * 与 {@code EntityAnimal.attackEntityFrom}（负效果分支）的合并承载。
     *
     * <p>顺序照抄：先记最近伤害者并判定逃跑，再通知同类、设 fleeingTick、AI 关闭时的移速修正、
     * 清目标、清发情。
     */
    public static void afterAnimalDamaged(EntityAnimal animal, DamageSource source) {
        if (animal.world.isRemote) {
            return;
        }
        Entity responsible = source.getTrueSource();
        if (responsible instanceof EntityLivingBase) {
            setLastHarmingEntity(animal, responsible);
            considerFleeing(animal);
        }
        if (!(animal instanceof EntityTameable) || !((EntityTameable) animal).isTamed()) {
            warnPeersOfAttacker(animal, animal.getClass(), responsible);
        }
        setFleeingTick(animal, 60);
        if (animal.isAIDisabled()) {
            applyFleeSpeedModifier(animal);
        }
        animal.setAttackTarget(null);
        animal.setRevengeTarget(null);
        animal.setInLove((EntityPlayer) null);
    }

    /** R196 {@code EntityLiving.warnPeersOfAttacker}：8×4×8 内同类一起记仇。 */
    private static void warnPeersOfAttacker(EntityAnimal source, Class<? extends EntityAnimal> peerClass,
                                            @Nullable Entity attacker) {
        if (attacker == null) {
            return;
        }
        AxisAlignedBB box = source.getEntityBoundingBox().expand(8.0D, 4.0D, 8.0D);
        List<EntityAnimal> peers = source.world.getEntitiesWithinAABB(peerClass, box);
        for (EntityAnimal peer : peers) {
            if (peer instanceof EntityTameable && ((EntityTameable) peer).isTamed()) {
                continue;
            }
            if (getLastHarmingEntity(peer) != null) {
                continue;
            }
            setLastHarmingEntity(peer, attacker);
            boolean decided = considerFleeing(peer);
            if (decided) {
                if (peer.isInLove()) {
                    peer.setInLove((EntityPlayer) null);
                }
                continue;
            }
            setLastHarmingEntity(peer, null);
        }
    }

    private static void applyFleeSpeedModifier(EntityLivingBase living) {
        IAttributeInstance attribute = living.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if (attribute != null && attribute.getModifier(FLEE_SPEED_UUID) == null) {
            attribute.applyModifier(FLEE_SPEED_MODIFIER);
        }
    }

    private static void removeFleeSpeedModifier(EntityLivingBase living) {
        IAttributeInstance attribute = living.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED);
        if (attribute != null && attribute.getModifier(FLEE_SPEED_UUID) != null) {
            attribute.removeModifier(FLEE_SPEED_MODIFIER);
        }
    }

    // ------------------------------------------------------------------ 每 tick

    /**
     * R196 {@code EntityLivingBase.onUpdate_}（{@code :1692-1708}）与
     * {@code EntityCreature.updateEntityActionState}（{@code :56-59}）的计时部分。
     *
     * <p>顺序：记忆倒计时递减 → 目标死亡或倒计时归零则清除 → 归零清 UUID / 否则每 10 tick 找回 →
     * {@code fleeingTick} 递减并在归零时移除移速修正 → 逃跑中每 100 tick 复查是否该停。
     */
    public static void tick(EntityAnimal animal) {
        if (animal.world.isRemote) {
            return;
        }
        NBTTagCompound tag = data(animal);
        int countdown = tag.getInteger(TAG_COUNTDOWN);
        if (countdown > 0) {
            --countdown;
            tag.setInteger(TAG_COUNTDOWN, countdown);
        }
        Entity last = getLastHarmingEntity(animal);
        if (last != null && (last.isDead || countdown == 0)) {
            setLastHarmingEntity(animal, null);
            countdown = 0;
        }
        if (countdown == 0) {
            if (!tag.getString(TAG_UUID).isEmpty()) {
                tag.setString(TAG_UUID, "");
            }
        } else {
            tryReinstateLastHarmingEntity(animal);
        }
        int fleeingTick = tag.getInteger(TAG_FLEEING_TICK);
        if (fleeingTick > 0) {
            --fleeingTick;
            tag.setInteger(TAG_FLEEING_TICK, fleeingTick);
            if (fleeingTick == 0) {
                removeFleeSpeedModifier(animal);
            }
        }
        if (isFleeing(animal) && animal.ticksExisted % 100 == 0) {
            considerStopFleeing(animal);
        }
    }

    // ------------------------------------------------------------------ 受惊传染

    /** R196 {@code Entity.getTicksExistedWithOffset}：{@code ticksExisted + entityId * 47}。 */
    static int getTicksExistedWithOffset(Entity entity) {
        return entity.ticksExisted + entity.getEntityId() * 47;
    }

    /**
     * R196 {@code EntityLivestock:296-306}：受惊/逃跑/已决定的牲畜每 20 tick 把惊慌传给
     * 8×4×8 内"看得见自己、且能寻到自己脚下"的其它牲畜。
     *
     * <p>调用点：{@link ICPMLivestock#tick}。每 4000 tick 清除一次
     * {@code has_been_spooked_by_other_animal} 防连锁无限传播。
     */
    static void tickContagion(EntityAnimal animal) {
        World world = animal.world;
        if (world.isRemote) {
            return;
        }
        if (hasBeenSpookedByOtherAnimal(animal) && world.getTotalWorldTime() % 4000L == 0L) {
            setHasBeenSpookedByOtherAnimal(animal, false);
        }
        if (!(hasDecidedToFlee(animal) || isFleeing(animal) || isSpooked(animal))) {
            return;
        }
        if (getTicksExistedWithOffset(animal) % 20 != 0) {
            return;
        }
        int footY = MathHelper.floor(animal.posY + 1.0E-4F);
        List<EntityAnimal> nearby = world.getEntitiesWithinAABB(EntityAnimal.class,
                animal.getEntityBoundingBox().expand(8.0D, 4.0D, 8.0D));
        for (EntityAnimal other : nearby) {
            if (other == animal || !ICPMLivestock.isLivestock(other)) {
                continue;
            }
            if (hasDecidedToFlee(other) || isFleeing(other) || isSpooked(other)
                    || hasBeenSpookedByOtherAnimal(other) || other.isDead) {
                continue;
            }
            if (!other.canEntityBeSeen(animal)) {
                continue;
            }
            if (!canPathTo(other, new BlockPos(MathHelper.floor(animal.posX), footY,
                    MathHelper.floor(animal.posZ)))) {
                continue;
            }
            spook(other);
            setHasBeenSpookedByOtherAnimal(other, true);
        }
    }

    /**
     * R196 {@code EntityLiving.canPathTo(x, y, z, max_distance)}：
     * 寻路终点必须恰好落在目标格。
     *
     * <p>1.12.2 的 {@code PathNavigate.getPathToXYZ} 无"最大路径长度"参数，
     * 这里与其它 AI 任务同口径只传坐标（路径长度上限按导航器自身设置）。
     */
    private static boolean canPathTo(EntityAnimal animal, BlockPos target) {
        net.minecraft.pathfinding.Path path = animal.getNavigator().getPathToXYZ(
                (double) target.getX(), (double) target.getY(), (double) target.getZ());
        if (path == null) {
            return false;
        }
        net.minecraft.pathfinding.PathPoint end = path.getFinalPathPoint();
        return end.x == target.getX() && end.y == target.getY() && end.z == target.getZ();
    }
}
