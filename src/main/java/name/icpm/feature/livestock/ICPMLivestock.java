package name.icpm.feature.livestock;

import java.util.List;
import java.util.Random;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityChicken;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.passive.EntityPig;
import net.minecraft.entity.passive.EntitySheep;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * R196 {@code EntityLivestock} 的三指标（food / water / freedom）与日常 tick。
 *
 * <p>判决源：{@code EntityLivestock.java:28-431} 全文、{@code EntityAnimal.java:127-152 procreate}、
 * {@code BlockGrass.java:208-245 onTrampledBy / getTramplingEffect}。
 *
 * <p><b>为什么不是新建实体类</b>：MITE 把牛/羊/猪/鸡统一挂在一个抽象基类下，1.12.2 的这四种
 * 是各自独立的原版类，不能改继承。所以这里改成"静态工具箱"：数据挂在
 * {@code entity.getEntityData()}（Forge 的持久 NBT，随实体存盘），行为由事件与 mixin 驱动。
 *
 * <p><b>同步</b>：food / water / freedom 是纯服务端数值（客户端不需要具体值），
 * 只有 {@code isWell} 与 {@code isThirsty} 两个布尔要同步 —— 渲染器靠它切"瘦弱"贴图，
 * 走原版 {@code EntityDataManager} 的 byte，跟 R196 的 dataWatcher 同构。
 */
public final class ICPMLivestock {

    /** R196 三个数值的 NBT 键名，保持与原文一致，方便对照存档。 */
    private static final String TAG_ROOT = "ICPM_Livestock";
    private static final String TAG_FOOD = "food";
    private static final String TAG_WATER = "water";
    private static final String TAG_FREEDOM = "freedom";
    private static final String TAG_PRODUCTION = "production_counter";
    private static final String TAG_MANURE_COUNTDOWN = "manure_countdown";
    private static final String TAG_SPOOKED = "has_been_spooked_by_other_animal";
    private static final String TAG_INIT = "initialized";
    private static final String TAG_TRAMPLE_X = "trample_x";
    private static final String TAG_TRAMPLE_Y = "trample_y";
    private static final String TAG_TRAMPLE_Z = "trample_z";
    private static final String TAG_SPAWN = "spawn_point";

    /**
     * R196 {@code data_object_id_is_well} / {@code is_thirsty} / {@code milk} 在 1.12.2 的承载。
     *
     * <p><b>为什么按实体类各建一份（2026-11-07 修）</b>：1.12.2 的
     * {@code EntityDataManager.createKey(clazz, serializer)} 分配的 id 是
     * 「沿父类链找到最近的已登记类，取它的 id + 1」（字节码实证：{@code EntityDataManager.createKey}
     * offset 105-160）。若把三者都挂在 {@code EntityAnimal.class} 上，第一个 key 会拿到
     * 与「第一个被加载的子类自己的 key」相同的 id —— 实测 {@code EntitySheep.DATA_COLOR}
     * 与它同为 13，羊一构造就抛 {@code IllegalArgumentException: Duplicate id value for 13!}，
     * 继而在 {@code WorldEntitySpawner} 里空指针崩服。
     *
     * <p>改成「每个实体类第一次用到时用自己的 class 创建并缓存」后：
     * 羊的 key = 羊已登记 id + 1，牛的 key = 牛已登记 id + 1，互不干扰；
     * 不同实体类型之间 id 相同无妨 —— 它们用的是各自的 {@code EntityDataManager} 实例。
     */
    private static final java.util.Map<Class<?>, DataParameter<Byte>> WELL_KEYS =
            new java.util.concurrent.ConcurrentHashMap<Class<?>, DataParameter<Byte>>();
    private static final java.util.Map<Class<?>, DataParameter<Byte>> THIRSTY_KEYS =
            new java.util.concurrent.ConcurrentHashMap<Class<?>, DataParameter<Byte>>();
    private static final java.util.Map<Class<?>, DataParameter<Integer>> MILK_KEYS =
            new java.util.concurrent.ConcurrentHashMap<Class<?>, DataParameter<Integer>>();

    @SuppressWarnings("unchecked")
    private static <T> DataParameter<T> keyFor(java.util.Map<Class<?>, DataParameter<T>> cache,
                                               Entity entity,
                                               net.minecraft.network.datasync.DataSerializer<T> serializer) {
        Class<?> clazz = entity.getClass();
        DataParameter<T> key = cache.get(clazz);
        if (key == null) {
            key = EntityDataManager.createKey((Class<? extends Entity>) clazz, serializer);
            cache.put(clazz, key);
        }
        return key;
    }

    /** R196 {@code data_object_id_is_well}：-1 = true，0 = false。 */
    public static DataParameter<Byte> wellKey(Entity entity) {
        return keyFor(WELL_KEYS, entity, DataSerializers.BYTE);
    }

    /** R196 {@code data_object_id_is_thirsty}。 */
    public static DataParameter<Byte> thirstyKey(Entity entity) {
        return keyFor(THIRSTY_KEYS, entity, DataSerializers.BYTE);
    }

    /**
     * R196 {@code EntityCow.data_object_id_milk}：0..100，满 100 才挤得出一桶。
     *
     * <p>必须同步 —— 挤奶是客户端先判、再发包的（{@code processInteract} 返回 false 就不发），
     * 客户端不知道奶量就会在"明明没奶"的时候也把手抬起来。
     */
    public static DataParameter<Integer> milkKey(Entity entity) {
        return keyFor(MILK_KEYS, entity, DataSerializers.VARINT);
    }

    /** R196 {@code EntityLivestock} 构造里的 {@code setManurePeriod(24000)}。 */
    private static final int BASE_MANURE_PERIOD = 24000;

    private ICPMLivestock() {
    }

    // ------------------------------------------------------------------ 范围

    /**
     * R196 里继承 {@code EntityLivestock} 的四个畜种：牛、羊、猪、鸡。
     * 马与可驯服生物不在其中。
     */
    public static boolean isLivestock(Entity entity) {
        return entity instanceof EntityCow
                || entity instanceof EntitySheep
                || entity instanceof EntityPig
                || entity instanceof EntityChicken;
    }

    // ------------------------------------------------------------------ 存储

    private static NBTTagCompound data(EntityAnimal animal) {
        NBTTagCompound root = animal.getEntityData();
        if (root.getTagId(TAG_ROOT) != 10) {
            root.setTag(TAG_ROOT, new NBTTagCompound());
        }
        return root.getCompoundTag(TAG_ROOT);
    }

    /**
     * R196 构造器里的初值：三项各 {@code 0.8 + rand * 0.2}，粪期按畜种倍率放大。
     *
     * <p>必须在服务端、实体进入世界后调用一次。构造器里调不行 —— 那会儿 Forge 的
     * {@code getEntityData()} 还没准备好，而且原版实体会先在客户端构造一份。
     */
    public static void initIfNeeded(EntityAnimal animal) {
        if (animal.world.isRemote || !isLivestock(animal)) {
            return;
        }
        NBTTagCompound tag = data(animal);
        if (tag.getBoolean(TAG_INIT)) {
            return;
        }
        Random rand = animal.getRNG();
        setFood(animal, 0.8F + rand.nextFloat() * 0.2F);
        setWater(animal, 0.8F + rand.nextFloat() * 0.2F);
        setFreedom(animal, 0.8F + rand.nextFloat() * 0.2F);
        tag.setInteger(TAG_MANURE_COUNTDOWN, manureCountdownFor(animal));
        // R196 的 Entity 有 spawn_x/y/z 字段，1.12.2 没有，这里自己记一份（AI 的兜底寻路要用）
        tag.setLong(TAG_SPAWN, animal.getPosition().toLong());
        tag.setBoolean(TAG_INIT, true);
    }

    /** R196 {@code Entity.spawn_x / spawn_y / spawn_z}：实体首次进入世界的位置。 */
    public static BlockPos getSpawnPoint(EntityAnimal animal) {
        NBTTagCompound tag = data(animal);
        if (!tag.hasKey(TAG_SPAWN)) {
            return animal.getPosition();
        }
        return BlockPos.fromLong(tag.getLong(TAG_SPAWN));
    }

    /**
     * R196 各畜种的粪期倍率：羊、猪 {@code ×2}，鸡 {@code ×8×2}（{@code EntitySheep:62}、
     * {@code EntityPig:60}、{@code EntityChicken:49}）。
     */
    private static int manurePeriodFor(EntityAnimal animal) {
        if (animal instanceof EntityChicken) {
            return BASE_MANURE_PERIOD * 16;
        }
        if (animal instanceof EntitySheep || animal instanceof EntityPig) {
            return BASE_MANURE_PERIOD * 2;
        }
        return BASE_MANURE_PERIOD;
    }

    /** R196 {@code setManurePeriod}：{@code (int)(Math.random() * period)}，用的是全局随机源。 */
    private static int manureCountdownFor(EntityAnimal animal) {
        return (int) (Math.random() * (double) manurePeriodFor(animal));
    }

    // ------------------------------------------------------------------ 指标读写

    /** R196 {@code setFood}：夹到 0..1，并刷新 isWell。 */
    public static void setFood(EntityAnimal animal, float value) {
        if (animal.world.isRemote) {
            return;
        }
        data(animal).setFloat(TAG_FOOD, MathHelper.clamp(value, 0.0F, 1.0F));
        setWell(animal, isWell(animal));
    }

    public static void addFood(EntityAnimal animal, float delta) {
        setFood(animal, getFood(animal) + delta);
    }

    public static float getFood(EntityAnimal animal) {
        return data(animal).getFloat(TAG_FOOD);
    }

    /** R196 {@code setWater}：与 setFood 同构，额外刷新 isThirsty。 */
    public static void setWater(EntityAnimal animal, float value) {
        if (animal.world.isRemote) {
            return;
        }
        data(animal).setFloat(TAG_WATER, MathHelper.clamp(value, 0.0F, 1.0F));
        setWell(animal, isWell(animal));
        setThirsty(animal, isThirsty(animal));
    }

    public static void addWater(EntityAnimal animal, float delta) {
        setWater(animal, getWater(animal) + delta);
    }

    public static float getWater(EntityAnimal animal) {
        return data(animal).getFloat(TAG_WATER);
    }

    public static void setFreedom(EntityAnimal animal, float value) {
        if (animal.world.isRemote) {
            return;
        }
        data(animal).setFloat(TAG_FREEDOM, MathHelper.clamp(value, 0.0F, 1.0F));
        setWell(animal, isWell(animal));
    }

    public static void addFreedom(EntityAnimal animal, float delta) {
        setFreedom(animal, getFreedom(animal) + delta);
    }

    public static float getFreedom(EntityAnimal animal) {
        return data(animal).getFloat(TAG_FREEDOM);
    }

    private static void setWell(EntityAnimal animal, boolean well) {
        animal.getDataManager().set(wellKey(animal), (byte) (well ? -1 : 0));
    }

    private static void setThirsty(EntityAnimal animal, boolean thirsty) {
        animal.getDataManager().set(thirstyKey(animal), (byte) (thirsty ? -1 : 0));
    }

    // ------------------------------------------------------------------ 状态判定

    /** R196 {@code isWell}：三项最小值 {@code >= 0.25}；客户端读同步位。 */
    public static boolean isWell(EntityAnimal animal) {
        if (animal.world.isRemote) {
            return animal.getDataManager().get(wellKey(animal)) != 0;
        }
        return Math.min(getFreedom(animal), Math.min(getFood(animal), getWater(animal))) >= 0.25F;
    }

    public static boolean isThirsty(EntityAnimal animal) {
        if (animal.world.isRemote) {
            return animal.getDataManager().get(thirstyKey(animal)) != 0;
        }
        return getWater(animal) < 0.5F;
    }

    public static boolean isHungry(EntityAnimal animal) {
        return getFood(animal) < 0.5F;
    }

    public static boolean isVeryHungry(EntityAnimal animal) {
        return getFood(animal) < 0.25F;
    }

    public static boolean isDesperateForFood(EntityAnimal animal) {
        return getFood(animal) < 0.05F;
    }

    public static boolean isVeryThirsty(EntityAnimal animal) {
        return getWater(animal) < 0.25F;
    }

    public static boolean isDesperateForWater(EntityAnimal animal) {
        return getWater(animal) < 0.05F;
    }

    // ------------------------------------------------------------------ 环境判定

    /** R196 {@code isFoodSource}：草方块与高草。 */
    public static boolean isFoodSource(World world, BlockPos pos) {
        if (!world.isBlockLoaded(pos)) {
            return false;
        }
        net.minecraft.block.Block block = world.getBlockState(pos).getBlock();
        return block == net.minecraft.init.Blocks.GRASS
                || block == net.minecraft.init.Blocks.TALLGRASS;
    }

    /** R196 {@code isWaterSource}：静止水 / 流动水 / 雪层 / 雪块 / 有水的炼药锅。 */
    public static boolean isWaterSource(World world, BlockPos pos, double eyeY) {
        if (!world.isBlockLoaded(pos)) {
            return false;
        }
        net.minecraft.block.Block block = world.getBlockState(pos).getBlock();
        if (block == net.minecraft.init.Blocks.WATER
                || block == net.minecraft.init.Blocks.SNOW_LAYER
                || block == net.minecraft.init.Blocks.SNOW) {
            return true;
        }
        if (block == net.minecraft.init.Blocks.CAULDRON) {
            // R196：锅沿要低于眼睛，且锅里确实有水（metadata > 0）
            int level = world.getBlockState(pos).getValue(net.minecraft.block.BlockCauldron.LEVEL);
            return (double) (pos.getY() + 1) < eyeY && level > 0;
        }
        return false;
    }

    /** R196 {@code isNearFood(chance)}：脚下 1 格见方的立柱里找草，牛有概率直接吃掉。 */
    public static boolean isNearFood(EntityAnimal animal, float chanceOfDestroyingFood) {
        return isNearFood(animal, MathHelper.floor(animal.posX), MathHelper.floor(animal.posY),
                MathHelper.floor(animal.posZ), chanceOfDestroyingFood);
    }

    public static boolean isNearFood(EntityAnimal animal, int x, int y, int z, float chanceOfDestroyingFood) {
        World world = animal.world;
        int height = MathHelper.floor(animal.height);
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dy = -1; dy <= height; ++dy) {
                for (int dz = -1; dz <= 1; ++dz) {
                    BlockPos pos = new BlockPos(x + dx, y + dy, z + dz);
                    if (!isFoodSource(world, pos)) {
                        continue;
                    }
                    if (chanceOfDestroyingFood > 0.0F && animal.getRNG().nextFloat() < chanceOfDestroyingFood) {
                        animal.world.destroyBlock(pos, false);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    public static boolean isNearWaterSource(EntityAnimal animal) {
        return isNearWaterSource(animal, MathHelper.floor(animal.posX), MathHelper.floor(animal.posY),
                MathHelper.floor(animal.posZ));
    }

    public static boolean isNearWaterSource(EntityAnimal animal, int x, int y, int z) {
        World world = animal.world;
        int height = MathHelper.floor(animal.height);
        double eyeY = animal.posY + (double) animal.getEyeHeight();
        for (int dx = -1; dx <= 1; ++dx) {
            for (int dy = -1; dy <= height; ++dy) {
                for (int dz = -1; dz <= 1; ++dz) {
                    if (!isWaterSource(world, new BlockPos(x + dx, y + dy, z + dz), eyeY)) {
                        continue;
                    }
                    // 水面被实心底面压住时喝不到
                    if (ICPMWorldScan.isBottomFaceSolid(world, x + dx, y + dy + 1, z + dz)) {
                        continue;
                    }
                    return true;
                }
            }
        }
        return false;
    }

    /** R196 {@code isCrowded()}：不露天，或 5×2×5 内活体超过 2 只。 */
    public static boolean isCrowded(EntityAnimal animal) {
        if (!ICPMWorldScan.isOutdoors(animal.world, MathHelper.floor(animal.posX),
                MathHelper.floor(animal.posY), MathHelper.floor(animal.posZ))) {
            return true;
        }
        List<EntityLiving> list = animal.world.getEntitiesWithinAABB(EntityLiving.class,
                animal.getEntityBoundingBox().grow(2.0D, 0.5D, 2.0D));
        return list.size() > 2;
    }

    public static boolean isCrowded(EntityAnimal animal, int x, int y, int z) {
        if (!ICPMWorldScan.isOutdoors(animal.world, x, y, z)) {
            return true;
        }
        AxisAlignedBB box = new AxisAlignedBB(x - 2, (double) y - 0.5D, z - 2,
                x + 2, (double) y + 0.5D, z + 2);
        List<EntityLiving> list = animal.world.getEntitiesWithinAABB(EntityLiving.class, box);
        return list.size() > 2;
    }

    // ------------------------------------------------------------------ 每日结算

    /**
     * R196 {@code updateWellness}：附近有草/水就涨 0.1，没有就掉 0.005；
     * 拥挤则掉自由度。牛在吃草时手上那 1% 的"连草皮一起啃掉"。
     *
     * @return 结算后是否处于良好状态
     */
    public static boolean updateWellness(EntityAnimal animal) {
        final float benefit = 0.1F;
        final float penalty = -0.005F;

        if (isNearFood(animal, animal instanceof EntityCow ? 0.01F : 0.0F)) {
            addFood(animal, benefit);
        } else {
            addFood(animal, penalty);
        }

        if (isNearWaterSource(animal)) {
            addWater(animal, benefit);
        } else if (isInRain(animal)) {
            // 淋雨只能解三分之一不到的渴
            addWater(animal, benefit / 10.0F);
        } else {
            addWater(animal, penalty);
        }

        if (!isCrowded(animal)) {
            addFreedom(animal, benefit);
        } else {
            addFreedom(animal, penalty);
        }
        return isWell(animal);
    }

    /** R196 {@code EntityLivingBase.isInRain()}：按"脚底 + 身高"那格判定。 */
    public static boolean isInRain(EntityAnimal animal) {
        return ICPMWorldScan.isInRain(animal.world,
                MathHelper.floor(animal.posX),
                MathHelper.floor(animal.posY + (double) animal.height),
                MathHelper.floor(animal.posZ));
    }

    /** 每 100 tick 一次的产出计数推进，R196 抽在 {@code onLivingUpdate} 里。 */
    static void advanceProductionCounter(EntityAnimal animal) {
        NBTTagCompound tag = data(animal);
        tag.setInteger(TAG_PRODUCTION, tag.getInteger(TAG_PRODUCTION) + 1);
    }

    public static int getProductionCounter(EntityAnimal animal) {
        return data(animal).getInteger(TAG_PRODUCTION);
    }

    public static void setProductionCounter(EntityAnimal animal, int value) {
        data(animal).setInteger(TAG_PRODUCTION, value);
    }

    // ------------------------------------------------------------------ tick

    /**
     * R196 {@code EntityLivestock.onLivingUpdate} 的服务端部分。
     *
     * <p>顺序照抄：先每 100 tick 做一次 wellness + 产出，再处理粪便与踩踏。
     * 粪便是"饿急了就不拉"（{@code isDesperateForFood} 时 countdown 冻结）。
     */
    public static void tick(EntityAnimal animal) {
        if (animal.world.isRemote || !isLivestock(animal)) {
            return;
        }
        initIfNeeded(animal);

        boolean child = animal.isChild();

        if (animal.ticksExisted % 100 == 0) {
            if (animal.getRNG().nextInt(10) > 0 && updateWellness(animal) && !child) {
                advanceProductionCounter(animal);
            }
            ICPMLivestockProduce.produceGoods(animal);
        }

        if (!child) {
            tickManure(animal);
            tickTrampling(animal);
        }
        // R196 EntityLivestock.onLivingUpdate:296-306：受惊/逃跑/已决定的牲畜把惊慌传给周围同类
        ICPMSpook.tickContagion(animal);
    }

    private static void tickManure(EntityAnimal animal) {
        if (isDesperateForFood(animal)) {
            return;
        }
        NBTTagCompound tag = data(animal);
        int countdown = tag.getInteger(TAG_MANURE_COUNTDOWN) - 1;
        if (countdown > 0) {
            tag.setInteger(TAG_MANURE_COUNTDOWN, countdown);
            return;
        }
        if (name.icpm.feature.items.ICPMItems.MANURE != null) {
            animal.entityDropItem(new net.minecraft.item.ItemStack(name.icpm.feature.items.ICPMItems.MANURE), 0.0F);
        }
        int period = manurePeriodFor(animal);
        // R196：period / 2 + rand(period)，即两次之间隔 0.5~1.5 个周期
        tag.setInteger(TAG_MANURE_COUNTDOWN, period / 2 + animal.getRNG().nextInt(period));
    }

    private static void tickTrampling(EntityAnimal animal) {
        if (!animal.onGround) {
            return;
        }
        NBTTagCompound tag = data(animal);
        if (animal.ticksExisted % 1000 == 0) {
            tag.setInteger(TAG_TRAMPLE_X, 0);
            tag.setInteger(TAG_TRAMPLE_Y, 0);
            tag.setInteger(TAG_TRAMPLE_Z, 0);
        }
        int x = MathHelper.floor(animal.posX);
        int y = MathHelper.floor(animal.posY) - 1;
        int z = MathHelper.floor(animal.posZ);
        if (x == tag.getInteger(TAG_TRAMPLE_X)
                && y == tag.getInteger(TAG_TRAMPLE_Y)
                && z == tag.getInteger(TAG_TRAMPLE_Z)) {
            return;
        }
        tag.setInteger(TAG_TRAMPLE_X, x);
        tag.setInteger(TAG_TRAMPLE_Y, y);
        tag.setInteger(TAG_TRAMPLE_Z, z);
        ICPMLivestockTrampling.onTrampledBy(animal.world, new BlockPos(x, y, z), animal);
    }

    // ------------------------------------------------------------------ 繁殖 / 吃食

    /**
     * R196 {@code adoptWellnessFromParents}：幼崽三项取双亲中较低的那个。
     * 1.12.2 挂在 {@code EntityAnimal.spawnBaby} 之后（mixin）。
     */
    public static void adoptWellnessFromParents(EntityAnimal child, Entity parentA, Entity parentB) {
        if (child.world.isRemote) {
            return;
        }
        setFood(child, Math.min(foodOf(parentA), foodOf(parentB)));
        setWater(child, Math.min(waterOf(parentA), waterOf(parentB)));
        setFreedom(child, Math.min(freedomOf(parentA), freedomOf(parentB)));
    }

    private static float foodOf(Entity entity) {
        return entity instanceof EntityAnimal && isLivestock(entity)
                ? getFood((EntityAnimal) entity) : 1.0F;
    }

    private static float waterOf(Entity entity) {
        return entity instanceof EntityAnimal && isLivestock(entity)
                ? getWater((EntityAnimal) entity) : 1.0F;
    }

    private static float freedomOf(Entity entity) {
        return entity instanceof EntityAnimal && isLivestock(entity)
                ? getFreedom((EntityAnimal) entity) : 1.0F;
    }

    /** R196 {@code EntityLivestock.onFoodEaten}：被喂一次 +0.5 饱食。 */
    public static void onFed(EntityAnimal animal) {
        if (animal.world.isRemote) {
            return;
        }
        addFood(animal, 0.5F);
    }

    /**
     * R196 {@code willEat}：血量满、状态又不算好、但也不饿的时候，动物拒食。
     * 意义是"别拿食物糊弄一头只是住得挤的牛"。
     */
    public static boolean willEat(EntityAnimal animal, boolean hasFullHealth) {
        return !(hasFullHealth && !isWell(animal) && !isHungry(animal));
    }

    /**
     * R196 {@code setGrowingAge}：幼崽饿急了或渴急了就不长大。
     *
     * @return true 表示应当拦下这次生长
     */
    public static boolean blocksGrowing(EntityAnimal animal, int previousAge, int newAge) {
        return animal.isChild() && newAge > previousAge
                && (isDesperateForFood(animal) || isDesperateForWater(animal));
    }

    /** R196 {@code getBlockPathWeight}：食物或水附近给 20 分，寻路会主动靠过去。 */
    public static float pathWeight(EntityAnimal animal, BlockPos pos) {
        World world = animal.world;
        BlockPos below = pos.down();
        if (isFoodSource(world, pos) || isFoodSource(world, below)
                || isNearFood(animal, pos.getX(), pos.getY(), pos.getZ(), 0.0F)) {
            return 20.0F;
        }
        if (!isWaterSource(world, pos, animal.posY + (double) animal.getEyeHeight())
                && !isWaterSource(world, below, animal.posY + (double) animal.getEyeHeight())
                && isNearWaterSource(animal, pos.getX(), pos.getY(), pos.getZ())) {
            return 20.0F;
        }
        return Float.NaN;
    }
}
