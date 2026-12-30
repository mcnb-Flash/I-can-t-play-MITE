package name.icpm.entity.monster

import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.DifficultyInstance
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.SpawnGroupData
import net.minecraft.world.entity.ai.attributes.AttributeSupplier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.monster.spider.Spider
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.level.ServerLevelAccessor
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.HitResult
import name.icpm.entity.ai.GetOutOfLavaGoal
import name.icpm.entity.ICPMEntities
import name.icpm.entity.projectile.ICPMWebEntity
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * R196 蜘蛛变种实体族（继承原版 Spider）。逐条对照 R196 反编译源码：
 *
 *  | 变种 | HP | 攻击 | 移速 | 剧毒 | 特殊 |
 *  |---|---|---|---|---|---|
 *  | 木蛛 WoodSpider | 6 | 1 | 0.8 | 240t | 音量×0.6/音调×1.2；明亮处索敌半径减半 |
 *  | 洞窟蛛 EntityCaveSpider | 16 | 4 | 1.0 | 480t | 体型 0.7；XP×2 |
 *  | 黑寡妇 EntityBlackWidowSpider | 6 | 1 | 0.8 | 960t | XP×8/5 |
 *  | 相位蛛 EntityPhaseSpider | 6 | 3 | 0.8 | — | **闪避制**：受击消耗闪避次数瞬移脱离并**抵消伤害**；每 100t 回补 1 次，上限 rand(3)+2 |
 *  | 恶魔蛛 EntityDemonSpider | 18 | 5 | 1.0 | 480t + 缓慢(50t, V) | 免火/免岩浆；XP×3 |
 *
 * R196 数值锚点：
 *  - 基准 `EntityArachnid.java:135-140`（HP12/followRange28/speed1.0/atk4）
 *  - 木蛛 `EntityWoodSpider.java:25-27,53`；洞窟 `EntityCaveSpider.java:24,39`；
 *    黑寡妇 `EntityBlackWidowSpider.java:16-18`；相位 `EntityPhaseSpider.java:30,37,140-156`；
 *    恶魔 `EntityDemonSpider.java:26-27,57-58,69-76`
 *
 * 吐网（R196 `EntityArachnid`）：`num_webs = rand.nextInt(4)`（洞窟/恶魔蛛不减 1，相位蛛恒 0）；
 * 每 `webThrowInterval`（洞窟/恶魔 200t，其余 500t）对 ≤8 格且视线可达的目标投出
 * `EntityWeb`（→ {@link ICPMWebEntity}），命中即放置蜘蛛网困住目标；
 * 被玩家击杀时剩余网数逐个掉落为线；NBT 键 `num_webs`。
 */
abstract class ICPMSpiderVariant(type: EntityType<out ICPMSpiderVariant>, level: Level) : Spider(type, level) {

    companion object {
        fun createAttributes(): AttributeSupplier.Builder = Spider.createAttributes()
            .add(Attributes.MAX_HEALTH, 12.0)
            .add(Attributes.ATTACK_DAMAGE, 4.0)
            .add(Attributes.MOVEMENT_SPEED, 1.0)
            .add(Attributes.FOLLOW_RANGE, 28.0)
    }

    protected abstract val healthValue: Double
    protected abstract val attackValue: Double
    protected abstract val moveSpeedValue: Double
    protected open val poisonDuration: Int = 0
    protected open val poisonAmplifier: Int = 0
    /** 命中附加的缓慢时长/等级（R196 恶魔蛛 moveSlowdown 50t, amplifier 5）。 */
    protected open val slowDuration: Int = 0
    protected open val slowAmplifier: Int = 0
    protected open val isFireImmune: Boolean = false

    /** R196 相位蛛：是否启用"闪避式瞬移"（受击抵消伤害并传送脱离）。 */
    protected open val hasEvasion: Boolean = false
    private var maxEvasions: Int = 0
    private var evasions: Int = 0

    /** R196 getTicksBetweenWebThrows：洞窟蛛/恶魔蛛 200t，其余 500t。 */
    protected open val webThrowInterval: Int = 500

    /** R196 构造器：洞窟蛛/恶魔蛛保有完整 0~3 发配额，其余变种减 1（0~2）。 */
    protected open val keepsFullWebQuiver: Boolean = false

    /** R196：相位蛛构造时不初始化 num_webs → 从不吐网。 */
    protected open val throwsWebs: Boolean = true

    /** 剩余可吐网次数（R196 num_webs）。 */
    private var websLeft: Int = 0

    override fun finalizeSpawn(
        level: ServerLevelAccessor,
        difficulty: DifficultyInstance,
        reason: EntitySpawnReason,
        spawnData: SpawnGroupData?
    ): SpawnGroupData? {
        val data = super.finalizeSpawn(level, difficulty, reason, spawnData)
        this.getAttribute(Attributes.MAX_HEALTH)?.baseValue = healthValue
        this.getAttribute(Attributes.ATTACK_DAMAGE)?.baseValue = attackValue
        this.getAttribute(Attributes.MOVEMENT_SPEED)?.baseValue = moveSpeedValue
        this.getAttribute(Attributes.FOLLOW_RANGE)?.baseValue = 28.0
        this.setHealth(healthValue.toFloat())
        if (hasEvasion) {
            // R196 EntityPhaseSpider:30 —— max_num_evasions = num_evasions = rand.nextInt(3) + 2（2~4）
            maxEvasions = random.nextInt(3) + 2
            evasions = maxEvasions
        }
        // R196 EntityArachnid 构造器（服务端）：num_webs = rand.nextInt(4)；
        // 非 洞窟/恶魔 变种再 -1；相位蛛恒 0
        websLeft = if (!throwsWebs) {
            0
        } else {
            val n = random.nextInt(4)
            if (n > 0 && !keepsFullWebQuiver) n - 1 else n
        }
        return data
    }

    /** R196 EntityArachnid.peacefulDuringDay() (:163-165)；木蛛/黑寡妇覆写为 false。 */
    protected open fun peacefulDuringDay(): Boolean = true

    /**
     * R196 EntityArachnid.checkSwitchingToPeaceful() (:72-80)：
     * 攻击玩家 + 白天可和平 + 亮度 > 0.5 + 最近伤害者非玩家 + 1/100 + 露天 → 放弃目标。
     * R196 WorldProvider.generateLightBrightnessTable：光照 13 对应亮度 0.617 > 0.5（12 仅 0.497）。
     */
    private fun icpmCheckSwitchingToPeaceful() {
        if (!peacefulDuringDay()) return
        if (this.target !is Player || this.lastHurtByMob is Player) return
        if (this.random.nextInt(100) != 0) return
        val pos = this.blockPosition()
        val level = this.level()
        if (level.getMaxLocalRawBrightness(pos) < 13 || !level.canSeeSky(pos)) return
        this.target = null
    }

    override fun tick() {
        super.tick()
        val level = this.level()
        if (!level.isClientSide) {
            icpmCheckSwitchingToPeaceful()
        }
        if (!level.isClientSide() && hasEvasion && evasions < maxEvasions && tickCount % 100 == 0) {
            // R196 EntityPhaseSpider:63-65 —— 每 100t 回补 1 次闪避（不超过上限）
            evasions++
        }
        // R196 EntityArachnid.onUpdate_ —— 剩网 > 0 且到达投网周期，
        // 且有 ≤8 格活体目标且视线可达 → 吐网
        if (!level.isClientSide && throwsWebs && websLeft > 0
            && tickCount % webThrowInterval == 0
        ) {
            val target = this.target
            if (target is LivingEntity && this.distanceTo(target) <= 8.0) {
                icpmTryThrowWeb(level as ServerLevel, target)
            }
        }
    }

    /**
     * R196 onUpdate_ 的视线检查 + attackEntityWithRangedAttack：
     * 先 眼→目标眼 做方块射线；被挡则把终点改为目标脚下+0.25×身高再测一次；
     * 两次均被挡才放弃。ClipContext.COLLIDER 对无碰撞箱的蜘蛛网天然忽略，
     * 等价 R196 的 setForThrownWeb。
     */
    private fun icpmTryThrowWeb(level: ServerLevel, target: LivingEntity) {
        val eye = this.eyePosition
        val toEye = level.clip(
            ClipContext(eye, target.eyePosition, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)
        )
        if (toEye.type != HitResult.Type.MISS) {
            val footLow = target.position().add(0.0, target.bbHeight * 0.25, 0.0)
            val toFoot = level.clip(
                ClipContext(eye, footLow, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)
            )
            if (toFoot.type != HitResult.Type.MISS) return
        }
        // R196 attackEntityWithRangedAttack —— lead=10 预测目标位置，
        // 垂直分量 = 目标眼高 - 1.1 - 网当前 y，抛物线补偿 = 水平距离 × 0.2，速度 0.8，无散布
        val web = ICPMWebEntity(ICPMEntities.WEB, this, level, ItemStack(Blocks.COBWEB))
        val lead = 10
        val dx = target.x + target.deltaMovement.x * lead - this.x
        val dy = target.y + target.eyeHeight - 1.1 - this.y
        val dz = target.z + target.deltaMovement.z * lead - this.z
        val arc = sqrt(dx * dx + dz * dz).toFloat() * 0.2f
        web.shoot(dx, dy + arc, dz, 0.8f, 0.0f)
        this.playSound(SoundEvents.ARROW_SHOOT, 1.0f, 1.0f / (random.nextFloat() * 0.4f + 0.8f))
        level.addFreshEntity(web)
        // R196：恶魔蛛 或 自身燃烧 → 网 setFire(10)（10 秒 = 200t），命中后点燃目标
        if (this is DemonSpiderEntity || this.isOnFire) {
            web.setRemainingFireTicks(200)
        }
        websLeft--
    }

    override fun hurtServer(serverLevel: ServerLevel, source: DamageSource, amount: Float): Boolean {
        if (isFireImmune && (source.`is`(DamageTypes.IN_FIRE) || source.`is`(DamageTypes.ON_FIRE) || source.`is`(DamageTypes.LAVA))) {
            return false
        }
        // R196 EntityPhaseSpider.attackEntityFrom:140-156 —— 坠落/火焰/中毒不可闪避；
        // 其余伤害在闪避次数 > 0 时：消耗 1 次 → 远离攻击者瞬移 → 成功则抵消本次伤害（返回 null）
        if (hasEvasion && evasions > 0
            && !source.`is`(DamageTypes.FALL)
            && !source.`is`(DamageTypes.IN_FIRE)
            && !source.`is`(DamageTypes.ON_FIRE)
            && !source.`is`(DamageTypes.MAGIC)
            && !serverLevel.isClientSide
        ) {
            val attacker: Entity? = source.directEntity ?: source.entity
            if (tryTeleportAwayFrom(serverLevel, attacker, 3.0)) {
                evasions--
                return false
            }
        }
        return super.hurtServer(serverLevel, source, amount)
    }

    /**
     * R196 EntityPhaseSpider.tryTeleportAwayFrom:106-137 —— 最多 64 次尝试，
     * 水平偏移 dx/dz ∈ [-5,5]、垂直 dy ∈ [-4,4]，跳过 |dx|<3 且 |dz|<3 的过近候选，
     * 且必须与威胁保持 >= min_distance；找到安全落点后瞬移。
     */
    private fun tryTeleportAwayFrom(serverLevel: ServerLevel, threat: Entity?, minDistance: Double): Boolean {
        val minSq = minDistance * minDistance
        val tx = threat?.x ?: this.x
        val tz = threat?.z ?: this.z
        val baseX = this.blockX
        val baseY = this.blockY
        val baseZ = this.blockZ
        repeat(64) {
            val dx = random.nextInt(11) - 5
            val dy = random.nextInt(9) - 4
            val dz = random.nextInt(11) - 5
            if (abs(dx) < 3 && abs(dz) < 3) return@repeat
            val nx = baseX + dx
            val nz = baseZ + dz
            val px = nx + 0.5
            val pz = nz + 0.5
            val dxT = px - tx
            val dzT = pz - tz
            if (dxT * dxT + dzT * dzT < minSq) return@repeat

            var ny = baseY + dy
            if (ny < serverLevel.minY + 1) return@repeat
            // 向下寻找第一个"上方可站立"的高度
            while (ny > serverLevel.minY + 1 && !serverLevel.getBlockState(BlockPos(nx, ny - 1, nz)).isSolid) {
                ny--
            }
            val feet = serverLevel.getBlockState(BlockPos(nx, ny, nz))
            val head = serverLevel.getBlockState(BlockPos(nx, ny + 1, nz))
            if (!feet.isAir || !head.isAir) return@repeat
            val ground = BlockPos(nx, ny - 1, nz)
            if (!serverLevel.getBlockState(ground).isSolid) return@repeat
            if (!serverLevel.getFluidState(ground).isEmpty) return@repeat

            if (this.randomTeleport(px, ny.toDouble(), pz, true)) {
                serverLevel.playSound(
                    null, this.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                    this.soundSource, 1.0f, 1.0f
                )
                return true
            }
        }
        return false
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        if (hasEvasion) {
            output.putInt("ICPMMaxEvasions", maxEvasions)
            output.putInt("ICPMEvasions", evasions)
        }
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        if (hasEvasion) {
            maxEvasions = input.getInt("ICPMMaxEvasions").orElse(0)
            evasions = input.getInt("ICPMEvasions").orElse(0)
        }
    }

    override fun doHurtTarget(serverLevel: ServerLevel, target: Entity): Boolean {
        val hit = super.doHurtTarget(serverLevel, target)
        // R196：命中并造成掉血后附加中毒（对任意 LivingEntity，不限玩家）
        if (hit && target is LivingEntity) {
            if (poisonDuration > 0) {
                target.addEffect(MobEffectInstance(MobEffects.POISON, poisonDuration, poisonAmplifier))
            }
            if (slowDuration > 0) {
                target.addEffect(MobEffectInstance(MobEffects.SLOWNESS, slowDuration, slowAmplifier))
            }
        }
        return hit
    }

    override fun getAmbientSound(): SoundEvent = SoundEvents.SPIDER_AMBIENT
    override fun getHurtSound(source: DamageSource): SoundEvent = SoundEvents.SPIDER_HURT
    override fun getDeathSound(): SoundEvent = SoundEvents.SPIDER_DEATH
}

/**
 * 木蛛：R196 `EntityWoodSpider.java:25-27,53` —— HP 6 / 攻击 1 / 移速 0.8 / 毒 240t。
 * 音量 ×0.6、音调 ×1.2；明亮处索敌半径减半。
 */
class WoodSpiderEntity(type: EntityType<out WoodSpiderEntity>, level: Level) : ICPMSpiderVariant(type, level) {
    override val healthValue: Double = 6.0
    override val attackValue: Double = 1.0
    override val moveSpeedValue: Double = 0.8
    override val poisonDuration: Int = 240
    // R196 EntityWoodSpider.java:35-38：木蛛白天不和平
    override fun peacefulDuringDay(): Boolean = false
    // R196 EntityWoodSpider.java:30-38：音量 ×0.6 / 音调 ×1.2
    override fun playSound(sound: SoundEvent, volume: Float, pitch: Float) {
        super.playSound(sound, volume * 0.6f, pitch * 1.2f)
    }
}

/** 洞窟蜘蛛：R196 `EntityCaveSpider.java:24,39` —— HP 16（攻击/移速继承基线 4/1.0）/ 毒 480t。 */
class CaveSpiderVariantEntity(type: EntityType<out CaveSpiderVariantEntity>, level: Level) : ICPMSpiderVariant(type, level) {
    override val healthValue: Double = 16.0
    override val attackValue: Double = 4.0
    override val moveSpeedValue: Double = 1.0
    override val poisonDuration: Int = 480
    // R196 EntityCaveSpider.java:44-47：XP ×2
    protected override fun getBaseExperienceReward(serverLevel: ServerLevel): Int =
        super.getBaseExperienceReward(serverLevel) * 2
}

/** 黑寡妇：R196 `EntityBlackWidowSpider`（继承木蛛）+ 毒 960t；XP ×8/5。 */
class BlackWidowEntity(type: EntityType<out BlackWidowEntity>, level: Level) : ICPMSpiderVariant(type, level) {
    override val healthValue: Double = 6.0
    override val attackValue: Double = 1.0
    override val moveSpeedValue: Double = 0.8
    override val poisonDuration: Int = 960
    // R196 EntityBlackWidowSpider extends EntityWoodSpider → 继承 peacefulDuringDay()=false
    override fun peacefulDuringDay(): Boolean = false
    // R196 EntityBlackWidowSpider.java:15-18：XP ×8/5
    protected override fun getBaseExperienceReward(serverLevel: ServerLevel): Int =
        super.getBaseExperienceReward(serverLevel) * 8 / 5
    // R196 EntityBlackWidowSpider extends EntityWoodSpider → 继承音量 ×0.6 / 音调 ×1.2
    override fun playSound(sound: SoundEvent, volume: Float, pitch: Float) {
        super.playSound(sound, volume * 0.6f, pitch * 1.2f)
    }
}

/**
 * 相位蜘蛛：R196 `EntityPhaseSpider` —— HP 6 / 攻击 3 / 移速 0.8。
 * 受击闪避：消耗次数瞬移脱离并抵消伤害，初始 2~4 次，每 100t 回补 1 次。
 */
class PhaseSpiderEntity(type: EntityType<out PhaseSpiderEntity>, level: Level) : ICPMSpiderVariant(type, level) {
    override val healthValue: Double = 6.0
    override val attackValue: Double = 3.0
    override val moveSpeedValue: Double = 0.8
    override val hasEvasion: Boolean = true
    // R196 EntityPhaseSpider.java:158-161：XP ×2
    protected override fun getBaseExperienceReward(serverLevel: ServerLevel): Int =
        super.getBaseExperienceReward(serverLevel) * 2
}

/** 恶魔蜘蛛：R196 `EntityDemonSpider.java:26-27,57-58,69-76` —— HP 18 / 攻击 5 / 移速 1.0 / 毒 480t + 缓慢 V 50t；免火免岩浆。吐网周期 200t，保有完整配额 0~3；投出的网带火。 */
class DemonSpiderEntity(type: EntityType<out DemonSpiderEntity>, level: Level) : ICPMSpiderVariant(type, level) {
    override val healthValue: Double = 18.0
    override val attackValue: Double = 5.0
    override val moveSpeedValue: Double = 1.0
    override val poisonDuration: Int = 480
    override val slowDuration: Int = 50
    override val slowAmplifier: Int = 5
    override val isFireImmune: Boolean = true
    override val webThrowInterval: Int = 200
    override val keepsFullWebQuiver: Boolean = true

    // R196 EntityDemonSpider.java:63-66：XP ×3
    protected override fun getBaseExperienceReward(serverLevel: ServerLevel): Int =
        super.getBaseExperienceReward(serverLevel) * 3

    override fun registerGoals() {
        super.registerGoals()
        // R196 EntityDemonSpider.java:20 —— task(4) EntityAIGetOutOfLava
        goalSelector.addGoal(4, GetOutOfLavaGoal(this, 1.0))
    }
}
