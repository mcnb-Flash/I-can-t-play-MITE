package name.icpm.feature.mob.elemental;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.IEntityLivingData;
import net.minecraft.entity.SharedMonsterAttributes;
import net.minecraft.entity.ai.EntityAIAttackMelee;
import net.minecraft.entity.ai.EntityAIBreakDoor;
import net.minecraft.entity.ai.EntityAIHurtByTarget;
import net.minecraft.entity.ai.EntityAILookIdle;
import net.minecraft.entity.ai.EntityAIMoveTowardsRestriction;
import net.minecraft.entity.ai.EntityAINearestAttackableTarget;
import net.minecraft.entity.ai.EntityAISwimming;
import net.minecraft.entity.ai.EntityAIWander;
import net.minecraft.entity.ai.EntityAIWatchClosest;
import net.minecraft.entity.monster.EntityIronGolem;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemTool;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.network.datasync.DataSerializers;
import net.minecraft.network.datasync.EntityDataManager;
import net.minecraft.pathfinding.PathNavigateGround;
import net.minecraft.potion.PotionEffect;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.World;

/**
 * R196 {@code EntityEarthElemental}（土元素，{@code EntityEarthElemental.java:1-401}）的 1.12.2 移植。
 *
 * <p>R196 里它挂在 {@code EntityAnimalWatcher extends EntityMob} 上，本端直接继承 {@link EntityMob}；
 * 子类 {@link EntityClayGolem} 是黏土傀儡。</p>
 *
 * <p><b>核心机制</b></p>
 * <ul>
 *   <li>{@code :49-51, :96-99, :145-184} 状态由 {@code type}（方块种类 + 岩浆位）与 {@code heat}（服务端热度）
 *       共同决定。服务端用 {@code heat >= 100} 判岩浆态，客户端只能看同步过来的类型位；
 *       黏土傀儡另有 {@code CLAY_HARDENED}（硬化）。</li>
 *   <li>{@code :244-298} 每 tick：泡水 → 淬火回普通态且热度清零；泡岩浆（黏土是着火）→
 *       热度 +1，到 100 转岩浆态；否则按降雨 +1、冻结群系 +1、脚部/脚下冰雪材质各 +1 降温，
 *       掉到 100 以下转回普通态；岩浆态淋雨时每 2~8 tick 响一次 {@code random.fizz}。</li>
 *   <li>{@code :186-202} 非普通黏土时几乎免疫一切伤害，例外仅：摔落、铁傀儡近战、
 *       手上拿着对该方块有效的工具、爆炸。</li>
 *   <li>{@code :306-316} 岩浆态命中 40% 点燃目标 1~8 秒。</li>
 *   <li>{@code :134-143} 只能生成在石头/黑曜石/下界岩/末地石上（黏土傀儡：黏土块），
 *       脚下是岩浆（黏土是火）时直接以岩浆态出生。</li>
 *   <li>{@code :322-336} 掉落脚下那种方块（石头掉圆石），经验 ×3。</li>
 * </ul>
 *
 * <p><b>平台取舍（逐条记录，无跳过）</b></p>
 * <ul>
 *   <li>R196 {@code getType()} 用 1.6.4 的 {@code blockID | (岩浆 ? 256 : 0)} 编码，
 *       1.12.2 已无数字 ID，本端改为「方块序号 0~5 + 岩浆位 {@code 0x08}」，
 *       语义一一对应（{@link #getBlock()} 由序号查表）。</li>
 *   <li>{@code getNaturalDefense(DamageSource)} 在 1.12.2 无此调用点，由
 *       {@code ICPMNaturalDefense} 接口交给 {@code ICPMArmorValueHooks.getTotalProtection} 汇总。</li>
 *   <li>{@code isImmuneTo(DamageSource)} 在 1.12.2 无对应，改在 {@code attackEntityFrom} 里先判后放行。</li>
 *   <li>{@code getBlockHarvestLevel()} / {@code EntityAnimalWatcher} 的挖方块 AI 属同一套系统，
 *       1.12.2 无「怪物挖方块」表达手段，按既有口径用 {@link EntityAIBreakDoor} 表达破障意图。</li>
 *   <li>{@code isEntityBiologicallyAlive() = false}（R196 {@code :347-350}）由
 *       {@code ICPMBiologicallyAlive} 接口表达；同时仍保留 {@code isPotionApplicable} 拒绝
 *       再生/中毒/凋零（R196 {@code EntityLivingBase.java:581-584} 的调用点）；
 *       {@code getCreatureAttribute()} 保持 {@code UNDEFINED}，避免连带让亡灵杀手附魔生效。</li>
 *   <li>{@code healsWithTime() = true}（R196 {@code :342-345}，显式覆写）同样走
 *       {@code ICPMBiologicallyAlive}；通用自愈见 {@code ICPMNaturalHealing}。</li>
 *   <li>{@code preysUpon(EntityVillager)} 只影响 R196 的猎物表，1.12.2 由目标 AI 直接表达（已加村民目标）。</li>
 *   <li>{@code isInPrecipitation} 1.12.2 无同名方法，按 R196 {@code World.isPrecipitatingAt}
 *       的三项条件（群系有降雨或血月期 / 正在降水 / 降水高度不高于自身）现算。</li>
 * </ul>
 */
public class EntityEarthElemental extends EntityMob
        implements name.icpm.feature.armor.ICPMNaturalDefense,
                   name.icpm.feature.heal.ICPMBiologicallyAlive {

    /** R196 {@code MAGMA_BIT = 256}：岩浆态标志位。1.12.2 用 byte 承载，位值改 0x08。 */
    private static final int MAGMA_BIT = 0x08;

    public static final int STONE_NORMAL = 0;
    public static final int STONE_MAGMA = MAGMA_BIT;
    public static final int OBSIDIAN_NORMAL = 1;
    public static final int OBSIDIAN_MAGMA = MAGMA_BIT | 1;
    public static final int NETHERRACK_NORMAL = 2;
    public static final int NETHERRACK_MAGMA = MAGMA_BIT | 2;
    public static final int END_STONE_NORMAL = 3;
    public static final int END_STONE_MAGMA = MAGMA_BIT | 3;
    public static final int CLAY_NORMAL = 4;
    public static final int CLAY_HARDENED = 5;

    /** 与上面六个「方块序号」一一对应的方块表（索引 = {@code type & 0x07}）。 */
    private static final Block[] BASE_BLOCKS = {
            Blocks.STONE, Blocks.OBSIDIAN, Blocks.NETHERRACK, Blocks.END_STONE, Blocks.CLAY, Blocks.HARDENED_CLAY
    };

    private static final DataParameter<Byte> TYPE =
            EntityDataManager.createKey(EntityEarthElemental.class, DataSerializers.BYTE);

    /** R196 {@code heat}：服务端热度，≥100 即岩浆态。不参与同步（客户端只看类型位）。 */
    private int heat = 0;
    private int ticksUntilNextFizzSound;

    public EntityEarthElemental(World world) {
        super(world);
        this.setSize(0.6F, 1.8F);
        // R196 :55 getNavigator().setBreakDoors(true)
        if (this.getNavigator() instanceof PathNavigateGround) {
            ((PathNavigateGround) this.getNavigator()).setBreakDoors(true);
        }
        // R196 :56-66：覆写前先清空 EntityMob 的默认 AI 表
        this.tasks.taskEntries.clear();
        this.targetTasks.taskEntries.clear();
        this.tasks.addTask(0, new EntityAISwimming(this));
        this.tasks.addTask(1, new EntityAIBreakDoor(this));
        // R196 :58-59 是「近战玩家 1.0」「近战村民 1.0(longMemory)」两条；
        // 1.12.2 的 EntityAIAttackMelee 不绑目标类（打谁由 targetTasks 决定），一条即可。
        this.tasks.addTask(2, new EntityAIAttackMelee(this, 1.0D, false));
        this.tasks.addTask(4, new EntityAIMoveTowardsRestriction(this, 1.0D));
        this.tasks.addTask(6, new EntityAIWander(this, 1.0D));
        this.tasks.addTask(7, new EntityAIWatchClosest(this, EntityPlayer.class, 8.0F));
        this.tasks.addTask(7, new EntityAILookIdle(this));
        this.targetTasks.addTask(1, new EntityAIHurtByTarget(this, true));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityPlayer.class, true));
        this.targetTasks.addTask(2, new EntityAINearestAttackableTarget(this, EntityVillager.class, false));
    }

    @Override
    protected void entityInit() {
        super.entityInit();
        this.dataManager.register(TYPE, (byte) STONE_NORMAL);
    }

    @Override
    protected void applyEntityAttributes() {
        super.applyEntityAttributes();
        this.getEntityAttribute(SharedMonsterAttributes.FOLLOW_RANGE).setBaseValue(20.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MOVEMENT_SPEED).setBaseValue(0.2D);
        this.getEntityAttribute(SharedMonsterAttributes.ATTACK_DAMAGE).setBaseValue(12.0D);
        this.getEntityAttribute(SharedMonsterAttributes.MAX_HEALTH).setBaseValue(30.0D);
    }

    // ------------------------------------------------------------------ 类型 / 热度

    protected int setType(int type) {
        this.dataManager.set(TYPE, (byte) type);
        return type;
    }

    public int getType() {
        return this.dataManager.get(TYPE) & 0xFF;
    }

    /** R196 {@code :154-159}：按脚下方块定类型，需要时直接转岩浆态。 */
    public void setTypeForBlock(Block block, boolean heated) {
        this.setType(block == Blocks.END_STONE ? END_STONE_NORMAL
                : (block == Blocks.NETHERRACK ? NETHERRACK_NORMAL
                : (block == Blocks.OBSIDIAN ? OBSIDIAN_NORMAL : STONE_NORMAL)));
        if (heated) {
            this.convertToMagma();
        }
    }

    /** R196 {@code :161-166}：服务端看热度，客户端看同步来的类型位。 */
    public boolean isMagma() {
        if (!this.world.isRemote) {
            return this.heat >= 100;
        }
        return (this.getType() & MAGMA_BIT) != 0;
    }

    /** R196 {@code :168-170}：严格按运行时类判断，子类只有黏土傀儡。 */
    public boolean isClay() {
        return this.getClass() == EntityClayGolem.class;
    }

    public boolean isNormalClay() {
        return this.isClay() && !this.isHardenedClay();
    }

    public boolean isHardenedClay() {
        if (!this.isClay()) {
            return false;
        }
        if (!this.world.isRemote && this.heat >= 100) {
            return true;
        }
        return this.getType() == CLAY_HARDENED;
    }

    /** R196 {@code :209-220}：热度拉满并转岩浆态（黏土转硬化黏土），类型变化时冒烟。 */
    public void convertToMagma() {
        this.heat = 1000;
        if (this.isClay()) {
            if (this.getType() != this.setType(CLAY_HARDENED)) {
                this.spawnSmokeParticles(1);
            }
            return;
        }
        if (this.getType() != this.setType(this.getType() | MAGMA_BIT)) {
            this.spawnSmokeParticles(1);
        }
    }

    /** R196 {@code :222-231}：热度清零并回普通态；{@code steam} 为真时冒蒸汽 + 嘶声。 */
    public void convertToNormal(boolean steam) {
        this.heat = 0;
        if (this.isClay()) {
            // R196 此处打一条「不该被调用」的错误日志并直接返回
            return;
        }
        if (this.getType() != this.setType(this.getType() & ~MAGMA_BIT) && steam) {
            this.causeQuenchEffect();
        }
    }

    // ------------------------------------------------------------------ 伤害与防护

    /** R196 {@code :82-89}：自然防御 4.0，仅对不穿甲的伤害生效。 */
    @Override
    public float getNaturalDefenseBonus(DamageSource source) {
        if (source != null && bypassesMundaneArmor(source)) {
            return 0.0F;
        }
        return 4.0F;
    }

    /** R196 {@code DamageSource.bypassesMundaneArmor()}（{@code DamageSource.java:117-119}）。 */
    private static boolean bypassesMundaneArmor(DamageSource source) {
        return source.isUnblockable() || source.isDamageAbsolute();
    }

    /** R196 {@code :186-202}：非普通黏土时只吃摔落 / 铁傀儡近战 / 有效工具 / 爆炸。 */
    protected boolean isImmuneTo(DamageSource source) {
        if (this.isNormalClay()) {
            return false;   // R196 走 super.isImmuneTo，基类默认不免疫
        }
        if (source == DamageSource.FALL) {
            return false;
        }
        if (isMelee(source) && source.getTrueSource() instanceof EntityIronGolem) {
            return false;
        }
        ItemStack heldItem = heldItemOfAttacker(source);
        if (!heldItem.isEmpty() && isEffectiveAgainst(heldItem, this.getBlock())) {
            return false;
        }
        return !source.isExplosion();
    }

    @Override
    public boolean attackEntityFrom(DamageSource source, float amount) {
        // R196 :354-361 isHarmedByFire/isHarmedByLava = false：火焰与岩浆伤害一律不吃。
        // 1.12.2 的 Entity.isImmuneToFire() 是 final 不能覆写，故在此按伤害类型拦截。
        if (source != null && (this.isImmuneTo(source) || source.isFireDamage())) {
            return false;
        }
        return super.attackEntityFrom(source, amount);
    }

    /** R196 {@code :363-366}：不被水推动。 */
    @Override
    public boolean isPushedByWater() {
        return false;
    }

    /** R196 {@code :368-371} {@code breathesAir = false}：不会溺水。 */
    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    /** R196 {@code :342-345}：土元素<b>显式覆写</b>为 true（基类「非亡灵」对它也成立，覆写是冗余保险）。 */
    @Override
    public boolean healsWithTime() {
        return true;
    }

    /** R196 {@code :347-350}：不是生物 —— 回血不出心形粒子，药水里的再生/中毒/凋零无效。 */
    @Override
    public boolean isBiologicallyAlive() {
        return false;
    }

    /** R196 {@code :348-351} {@code isEntityBiologicallyAlive = false}：再生/中毒/凋零无效。 */
    @Override
    public boolean isPotionApplicable(PotionEffect effect) {
        if (effect == null) {
            return super.isPotionApplicable(effect);
        }
        if (effect.getPotion() == net.minecraft.init.MobEffects.REGENERATION
                || effect.getPotion() == net.minecraft.init.MobEffects.POISON
                || effect.getPotion() == net.minecraft.init.MobEffects.WITHER) {
            return false;
        }
        return super.isPotionApplicable(effect);
    }

    // ------------------------------------------------------------------ 生成

    /** R196 {@code :161-170} / {@code EntityClayGolem:29-31}：脚下必须是特定方块。 */
    public boolean isValidBlock(Block block) {
        return block == Blocks.STONE || block == Blocks.OBSIDIAN
                || block == Blocks.NETHERRACK || block == Blocks.END_STONE;
    }

    @Override
    public boolean getCanSpawnHere() {
        return this.isValidBlock(this.getBlockBelow()) && super.getCanSpawnHere();
    }

    /** R196 {@code :115-118}：下界不看光照。 */
    @Override
    protected boolean isValidLightLevel() {
        return this.world.provider.getDimension() == -1 || super.isValidLightLevel();
    }

    /** R196 {@code :139-143}：按脚下方块定类型，脚下是岩浆（黏土是火）时直接岩浆态出生。 */
    @Override
    public IEntityLivingData onInitialSpawn(DifficultyInstance difficulty, IEntityLivingData livingdata) {
        Material feet = this.getBlockMaterialAtFeet();
        this.setTypeForBlock(this.getBlockBelow(),
                feet == Material.LAVA || (this.isClay() && feet == Material.FIRE));
        return super.onInitialSpawn(difficulty, livingdata);
    }

    /** R196 {@code :338-341}。 */
    @Override
    public int getMaxSpawnedInChunk() {
        return 1;
    }

    /** R196 {@code :120-123}：寻路权重恒 0。 */
    @Override
    public float getBlockPathWeight(BlockPos pos) {
        return 0.0F;
    }

    // ------------------------------------------------------------------ 方块与环境

    /** R196 {@code :318-320}：由类型低三位查方块。 */
    public Block getBlock() {
        return BASE_BLOCKS[this.getType() & 0x07];
    }

    /** R196 {@code :126-128}。 */
    public Block getBlockBelow() {
        BlockPos pos = new BlockPos(MathHelper.floor(this.posX),
                MathHelper.floor(this.getEntityBoundingBox().minY) - 1, MathHelper.floor(this.posZ));
        return this.world.getBlockState(pos).getBlock();
    }

    /** R196 {@code EntityLivingBase.getBlockMaterialAtFeet()}：脚部所在方块的材质。 */
    public Material getBlockMaterialAtFeet() {
        BlockPos pos = new BlockPos(MathHelper.floor(this.posX),
                MathHelper.floor(this.getEntityBoundingBox().minY), MathHelper.floor(this.posZ));
        return this.world.getBlockState(pos).getMaterial();
    }

    /** R196 {@code :373-384}：岩浆态自身发光（最低亮度 80）。 */
    @Override
    public int getBrightnessForRender() {
        int brightness = super.getBrightnessForRender();
        if (!this.isMagma()) {
            return brightness;
        }
        int blockLight = brightness & 0xFF;
        int skyLight = brightness >> 16;
        blockLight = Math.max(blockLight, 80);
        skyLight = Math.max(skyLight, 80);
        return skyLight << 16 | blockLight;
    }

    /** R196 {@code World.isPrecipitatingAt}（{@code World.java:4449-4451}）的 1.12.2 复刻。 */
    public boolean isInPrecipitation() {
        BlockPos pos = new BlockPos(MathHelper.floor(this.posX),
                MathHelper.floor(this.getEntityBoundingBox().minY + this.height), MathHelper.floor(this.posZ));
        if (!this.world.isRaining()) {
            return false;
        }
        boolean bloodMoon = name.icpm.feature.moon.ICPMMoonPhase.isBloodMoon(this.world);
        if (this.world.getBiome(pos).getRainfall() <= 0.0F && !bloodMoon) {
            return false;
        }
        return this.world.getPrecipitationHeight(pos).getY() <= pos.getY();
    }

    /**
     * R196 {@code Entity.isInFire()}（{@code Entity.java:704-709}）：包围盒与火方块相交。
     * 1.12.2 用 {@code World.isMaterialInBB} 走同一判定（收缩 0.001 与原作一致）。
     */
    private boolean isInFireBlock() {
        return this.world.isMaterialInBB(
                this.getEntityBoundingBox().grow(-0.001D, -0.001D, -0.001D), Material.FIRE);
    }

    /** R196 {@code World.isFreezing(x,z)} = {@code biome.temperature <= 0.15}。 */
    private boolean isBiomeFreezing(BlockPos pos) {
        return this.world.getBiome(pos).getDefaultTemperature() <= 0.15F;
    }

    /** R196 {@code Material.isFreezing()} = 雪或冰。 */
    private static boolean isFreezingMaterial(IBlockState state) {
        Material material = state.getMaterial();
        return material == Material.SNOW || material == Material.ICE;
    }

    // ------------------------------------------------------------------ 每 tick

    @Override
    public void onLivingUpdate() {
        // R196 canCatchFire() = isHarmedByFire() = false：点不着。
        // 1.12.2 的火方块与岩浆仍会 setFire，故每 tick 主动熄灭以表达「不可燃」。
        if (this.isBurning()) {
            this.extinguish();
        }
        super.onLivingUpdate();
        if (this.world.isRemote) {
            if (!this.isInWater() && this.isMagma() && this.isInPrecipitation()) {
                this.spawnSteamParticles(1);
            }
            return;
        }
        if (this.isInWater()) {
            if (this.isMagma()) {
                this.convertToNormal(true);
            }
            this.heat = 0;
            return;
        }
        boolean heatedByLava = this.isInLava() || (this.isClay() && this.isInFireBlock());
        if (heatedByLava) {
            if (this.heat < 1000 && ++this.heat == 100) {
                this.convertToMagma();
            }
        } else if (this.heat > 0) {
            boolean wasMagma = this.isMagma();
            int cooling = 1;
            if (this.isInPrecipitation()) {
                ++cooling;
            }
            BlockPos footPos = new BlockPos(MathHelper.floor(this.posX),
                    MathHelper.floor(this.getEntityBoundingBox().minY), MathHelper.floor(this.posZ));
            if (this.isBiomeFreezing(footPos)) {
                ++cooling;
            }
            if (isFreezingMaterial(this.world.getBlockState(footPos))) {
                ++cooling;
            }
            if (isFreezingMaterial(this.world.getBlockState(footPos.down()))) {
                ++cooling;
            }
            this.heat -= cooling;
            if (this.heat < 0) {
                this.heat = 0;
            }
            if (wasMagma && !this.isMagma()) {
                this.convertToNormal(this.isInPrecipitation());
            }
        }
        if (this.isMagma() && this.isInPrecipitation() && --this.ticksUntilNextFizzSound <= 0) {
            this.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 0.7F,
                    1.6F + (this.rand.nextFloat() - this.rand.nextFloat()) * 0.4F);
            this.ticksUntilNextFizzSound = this.rand.nextInt(7) + 2;
        }
    }

    /** R196 {@code :233-241}：雷击直接转岩浆态（黏土转硬化），已在岩浆态则补满热度。 */
    @Override
    public void onStruckByLightning(net.minecraft.entity.effect.EntityLightningBolt lightning) {
        super.onStruckByLightning(lightning);
        if (!this.isMagma() && !this.isHardenedClay()) {
            this.convertToMagma();
        } else if (this.heat < 1000) {
            this.heat = 1000;
        }
    }

    /** R196 {@code :305-316}：挥臂后若命中且处于岩浆态，40% 点燃目标 1~8 秒。 */
    @Override
    public boolean attackEntityAsMob(Entity target) {
        this.swingArm(EnumHand.MAIN_HAND);
        boolean hit = super.attackEntityAsMob(target);
        if (hit && this.isMagma() && this.getRNG().nextFloat() < 0.4F) {
            target.setFire(1 + this.rand.nextInt(8));
        }
        return hit;
    }

    // ------------------------------------------------------------------ 粒子

    private void spawnParticles(EnumParticleTypes kind, int count, double motion) {
        for (int i = 0; i < count; i++) {
            double dx = this.rand.nextGaussian() * motion;
            double dy = this.rand.nextGaussian() * motion;
            double dz = this.rand.nextGaussian() * motion;
            this.world.spawnParticle(kind, this.posX,
                    this.getEntityBoundingBox().minY + this.height + this.rand.nextFloat() * 0.2F,
                    this.posZ, dx, dy, dz);
        }
    }

    /** R196 {@code Entity.spawnSteamParticles}。 */
    public void spawnSteamParticles(int count) {
        this.spawnParticles(EnumParticleTypes.EXPLOSION_NORMAL, count, 0.02D);
    }

    /** R196 {@code Entity.spawnSmokeParticles}。 */
    public void spawnSmokeParticles(int count) {
        this.spawnParticles(EnumParticleTypes.SMOKE_NORMAL, count, 0.02D);
    }

    /** R196 {@code Entity.causeQuenchEffect()}：蒸汽 + 嘶声。 */
    public void causeQuenchEffect() {
        this.spawnSteamParticles(8);
        this.playSound(SoundEvents.BLOCK_FIRE_EXTINGUISH, 1.0F, 1.0F);
    }

    // ------------------------------------------------------------------ 掉落与音效

    /** R196 {@code :322-331}：掉落脚下那种方块，石头掉圆石。 */
    @Override
    protected void dropFewItems(boolean wasRecentlyHit, int lootingModifier) {
        Block block = this.getBlock();
        Block drop = block == Blocks.STONE ? Blocks.COBBLESTONE : block;
        this.dropItem(Item.getItemFromBlock(drop), 1);
    }

    /** 自定义掉落，不挂原版战利品表。 */
    @Override
    protected net.minecraft.util.ResourceLocation getLootTable() {
        return null;
    }

    /** R196 {@code :333-336}：经验 ×3（基值 5 → 15）。 */
    @Override
    protected int getExperiencePoints(EntityPlayer player) {
        return super.getExperiencePoints(player) * 3;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.ENTITY_IRONGOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ENTITY_IRONGOLEM_DEATH;
    }

    /** R196 {@code :396-400}：先播方块脚步声，再叠一层铁傀儡脚步（音量 0.25）。 */
    @Override
    protected void playStepSound(BlockPos pos, Block blockIn) {
        super.playStepSound(pos, blockIn);
        this.playSound(SoundEvents.ENTITY_IRONGOLEM_STEP, 0.25F, 1.0F);
    }

    // ------------------------------------------------------------------ NBT

    @Override
    public void writeEntityToNBT(NBTTagCompound compound) {
        super.writeEntityToNBT(compound);
        compound.setShort("type", (short) this.getType());
        compound.setShort("heat", (short) this.heat);
    }

    @Override
    public void readEntityFromNBT(NBTTagCompound compound) {
        super.readEntityFromNBT(compound);
        this.setType(compound.getShort("type"));
        this.heat = compound.getShort("heat");
    }

    // ------------------------------------------------------------------ 工具

    /** R196 {@code DamageSource.isMelee()} = {@code !isProjectile && !isIndirect}。 */
    private static boolean isMelee(DamageSource source) {
        return !source.isProjectile() && source.getImmediateSource() instanceof EntityLivingBase;
    }

    /** R196 {@code DamageSource.getItemAttackedWith()}：攻击者手上的物品。 */
    private static ItemStack heldItemOfAttacker(DamageSource source) {
        if (source.getTrueSource() instanceof EntityLivingBase) {
            return ((EntityLivingBase) source.getTrueSource()).getHeldItemMainhand();
        }
        return ItemStack.EMPTY;
    }

    /** R196 {@code ItemTool.isEffectiveAgainstBlock(block, 0)}：材质匹配且采掘等级够。 */
    private static boolean isEffectiveAgainst(ItemStack stack, Block block) {
        Item item = stack.getItem();
        if (!(item instanceof ItemTool)) {
            return false;
        }
        IBlockState state = block.getDefaultState();
        if (item.getDestroySpeed(stack, state) <= 1.0F) {
            return false;
        }
        String toolClass = block.getHarvestTool(state);
        int required = block.getHarvestLevel(state);
        int have = item.getHarvestLevel(stack, toolClass == null ? "" : toolClass, null, state);
        return have >= required;
    }
}
