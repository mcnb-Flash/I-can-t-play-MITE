package name.icpm.entity.monster

import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Difficulty
import net.minecraft.world.DifficultyInstance
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.MobSpawnType
import net.minecraft.world.entity.SpawnGroupData
import net.minecraft.world.entity.ai.attributes.AttributeSupplier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.entity.monster.Slime
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.Level
import net.minecraft.world.level.ServerLevelAccessor
import net.minecraft.nbt.CompoundTag
import net.minecraft.util.RandomSource
import name.icpm.common.ICPMDissolveHelper
import kotlin.math.floor
import kotlin.math.sin

/**
 * R196 EntityGelatinousCube 移植（基类）。继承原版 Slime 获得跳动/分裂/挤压动画，补充：
 * 酸碱接触伤害、溶解方块/物品、进食、免疫、生成规则。
 */
abstract class GelatinousCubeEntity(type: EntityType<Slime>, level: Level) : Slime(type, level) {

    companion object {
        const val BLOCK_FEED_MAX = 20
        const val ITEM_FEED_MAX = 20

        fun createAttributes(): AttributeSupplier.Builder = Monster.createMonsterAttributes()
            .add(Attributes.ATTACK_DAMAGE)
            .add(Attributes.MAX_HEALTH, 1.0)
            .add(Attributes.MOVEMENT_SPEED, 0.2)

        fun checkGelatinousCubeSpawnRules(
            entityType: EntityType<Mob>, level: ServerLevelAccessor, reason: MobSpawnType,
            pos: BlockPos, random: RandomSource
        ): Boolean {
            if (level.getDifficulty() == Difficulty.PEACEFUL) return false
            return Mob.checkMobSpawnRules(entityType as EntityType<Mob>, level, reason, pos, random)
        }
    }

    /** 攻击强度倍率：攻击伤害 = size * multiplier */
    abstract val attackStrengthMultiplier: Int

    /** 是否为酸性（ooze/pudding），酸性可溶解物品/更快溶解方块 */
    abstract val isAcidicType: Boolean

    /** 是否含胃蛋白酶（jelly/blob/slime），可溶解软方块 */
    abstract val isPepsinType: Boolean

    /** 命中时是否施加饥饿（blob） */
    open val appliesHungerOnHit: Boolean = false

    /** 自然生成最大尺寸（ooze 为 2，其余 4） */
    open val maxNaturalSize: Int = 4

    /** 是否对岩浆/熔岩免疫（pudding 免疫火焰） */
    open val lavaImmune: Boolean = false

    private var blockFeedCountdown = 0
    private var itemFeedCountdown = 0
    private val dissolvingProgress = mutableMapOf<BlockPos, Int>()
    private var ticksUntilNextFizzSound = 0

    override fun getParticleType(): ParticleOptions = ParticleTypes.ITEM_SLIME

    protected fun isFeeding(): Boolean = blockFeedCountdown > 0 || itemFeedCountdown > 0

    private fun setBlockFeeding(countdown: Int) {
        blockFeedCountdown = countdown.coerceIn(0, BLOCK_FEED_MAX)
    }

    private fun setItemFeeding(countdown: Int) {
        itemFeedCountdown = countdown.coerceIn(0, ITEM_FEED_MAX)
    }

    override fun getAttackDamage(): Float = (getSize() * attackStrengthMultiplier).toFloat()

    override fun getJumpDelay(): Int = if (getTarget() != null) 10 else random.nextInt(81) + 40

    override fun setSize(size: Int, heal: Boolean) {
        super.setSize(size, heal)
        xpReward = size * (attackStrengthMultiplier + if (isAcidicType) 1 else 0)
    }

    override fun dealDamage(target: LivingEntity) {
        super.dealDamage(target)
        if (level() !is ServerLevel) return
        if (target !is Player) return
        target.addEffect(MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 0))
        if (appliesHungerOnHit) target.addEffect(MobEffectInstance(MobEffects.HUNGER, 50, 5))
        if (isAcidicType) damagePlayerArmor(target)
    }

    private fun damagePlayerArmor(player: Player) {
        val dmg = (0.05f * getSize() * attackStrengthMultiplier).toInt().coerceAtLeast(1)
        for (slot in listOf(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET)) {
            val stack = player.getItemBySlot(slot)
            if (stack.isEmpty) continue
            stack.hurtAndBreak(dmg, player) {}
        }
    }

    private fun dissolveBlocksAndItems() {
        val serverLevel = level() as? ServerLevel ?: return
        val expanded = boundingBox.inflate(0.01, 0.01, 0.01)
        var feeding = false
        val minX = floor(expanded.minX).toInt(); val minY = floor(expanded.minY).toInt(); val minZ = floor(expanded.minZ).toInt()
        val maxX = floor(expanded.maxX).toInt(); val maxY = floor(expanded.maxY).toInt(); val maxZ = floor(expanded.maxZ).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            val p = BlockPos(x, y, z)
            if (level().getBlockState(p).isAir) continue
            val period = ICPMDissolveHelper.getDissolvePeriod(level(), p)
            if (period == -1) continue
            if (period == 0) {
                ICPMDissolveHelper.dissolveBlock(level(), p)
                feeding = true
                continue
            }
            val progress = (dissolvingProgress[p] ?: 0) + getSize()
            if (progress >= period) {
                ICPMDissolveHelper.dissolveBlock(level(), p)
                dissolvingProgress.remove(p)
                feeding = true
            } else {
                dissolvingProgress[p] = progress
                feeding = true
            }
        }
        setBlockFeeding(if (feeding) BLOCK_FEED_MAX else 0)

        var itemsDamaged = false
        for (item in level().getEntitiesOfClass(ItemEntity::class.java, expanded)) {
            if (item.getItem().isEmpty) continue
            item.setPickUpDelay(60)
            if (item.hurt(damageSources().generic(), 1.0f)) itemsDamaged = true
        }
        setItemFeeding(if (itemsDamaged) ITEM_FEED_MAX else 0)
    }

    override fun tick() {
        super.tick()
        if (level() is ServerLevel) {
            if (tickCount % 20 == 0) dissolveBlocksAndItems()
            if (isInLava()) {
                if (--ticksUntilNextFizzSound <= 0) {
                    level().playSound(
                        null, x, y, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE,
                        0.7f, 1.6f + (random.nextFloat() - random.nextFloat()) * 0.4f
                    )
                    ticksUntilNextFizzSound = random.nextInt(7) + 2
                }
            }
        }
        if (isFeeding()) targetSquish = (sin(tickCount / 5.0) * 0.1f).toFloat()
    }

    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (isAcidicType && !isVulnerableToAcidic(source)) return false
        return super.hurt(source, amount)
    }

    protected open fun isVulnerableToAcidic(source: DamageSource): Boolean {
        if (source.`is`(DamageTypes.LAVA)) return true
        if (ICPMDamageAspects.hasMagicAspect(source)) return true
        if (lavaImmune) {
            if (source.`is`(DamageTypes.ON_FIRE) || source.`is`(DamageTypes.IN_FIRE)
                || source.`is`(DamageTypes.HOT_FLOOR)
                || source.`is`(DamageTypes.FIREBALL)
            ) return true
        }
        return false
    }

    override fun finalizeSpawn(
        level: ServerLevelAccessor, difficulty: DifficultyInstance, reason: MobSpawnType,
        spawnData: SpawnGroupData?, tag: CompoundTag?
    ): SpawnGroupData? {
        val size = (1 shl random.nextInt(3)).coerceAtMost(maxNaturalSize)
        setSize(size, true)
        return super.finalizeSpawn(level, difficulty, reason, spawnData, tag)
    }

    override fun isDealsDamage(): Boolean = !isTiny() && isEffectiveAi()
}
