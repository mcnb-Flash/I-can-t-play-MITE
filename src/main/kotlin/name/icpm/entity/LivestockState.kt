package name.icpm.entity

import name.icpm.ICPMItems
import net.minecraft.core.BlockPos
import net.minecraft.nbt.CompoundTag
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.animal.Animal
import net.minecraft.world.entity.animal.Chicken
import net.minecraft.world.entity.animal.Cow
import net.minecraft.world.entity.animal.Pig
import net.minecraft.world.entity.animal.Sheep
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.FarmBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.material.Fluids
import net.minecraft.world.phys.AABB
import net.minecraft.world.entity.ai.attributes.Attributes
import java.util.UUID
import java.util.WeakHashMap

/**
 * MITE 牲畜生理状态容器（R196 EntityLivestock 移植，Forge 1.20.1）。
 *
 * 跨类状态走独立静态表（WeakHashMap<Entity, LivestockState>）：
 * 之前把状态作为 mixin 字段挂在 {@code @Mixin({Cow,Pig,Sheep,Chicken})} 上再织入继承方法，
 * 导致 Mixin 抛 "target class not supported" 崩溃。正确做法：逻辑放到以声明类祖先为目标的
 * mixin / Forge 事件，运行时按实体查表。
 */
class LivestockState {

    var food = 1.0f
    var water = 1.0f
    var freedom = 1.0f
    var productionCounter = 0
    var manurePeriod = 24000
    var manureCountdown = 0
    var lastTrampledX = 0
    var lastTrampledY = 0
    var lastTrampledZ = 0
    var initialized = false
    var cowHpDone = false
    var milk = 0
    var spookedUntil = 0L
    var hasBeenSpookedByOtherAnimal = false
    var lastHurtTime = 0

    /** 吓到本动物的攻击者 UUID（R196 的 last_harming_entity）。null 表示当前没有追逃目标。 */
    var fleeAttackerUUID: UUID? = null

    /** 是否已决定逃跑（R196 的 has_decided_to_flee）：由 considerFleeing 在重伤+临近攻击者时 50% 决定。 */
    var hasDecidedToFlee = false

    // ===================== 健康 / 判定 =====================

    fun isWell(): Boolean = minOf(freedom, minOf(food, water)) >= 0.25f

    fun isHungry(): Boolean = food < 0.5f

    fun isVeryHungry(): Boolean = food < 0.25f

    fun isDesperateForFood(): Boolean = food < 0.05f

    fun isThirsty(): Boolean = water < 0.5f

    fun isVeryThirsty(): Boolean = water < 0.25f

    fun isDesperateForWater(): Boolean = water < 0.05f

    fun addFood(f: Float) {
        food = clamp(food + f)
    }

    fun addWater(f: Float) {
        water = clamp(water + f)
    }

    fun addFreedom(f: Float) {
        freedom = clamp(freedom + f)
    }

    fun isSpooked(self: Entity): Boolean = spookedUntil > self.level().gameTime

    fun spook(until: Long) {
        if (until > spookedUntil) {
            spookedUntil = until
        }
        hasBeenSpookedByOtherAnimal = true
    }

    fun setFleeAttacker(uuid: UUID?) {
        this.fleeAttackerUUID = uuid
    }

    // ===================== R196 受惊状态机 =====================

    /** 重伤判定：血量不足上限 20%（R196 EntityLivingBase.isBadlyWounded）。 */
    fun isBadlyWounded(e: LivingEntity): Boolean = e.health / e.maxHealth < 0.2f

    /**
     * 解析 fleeAttackerUUID 为存活的攻击者实体（R196 getLastHarmingEntity）。
     * 攻击者已消失/死亡则返回 null。
     */
    fun getFleeAttacker(self: Animal): LivingEntity? {
        val uuid = fleeAttackerUUID ?: return null
        val e = (self.level() as ServerLevel).getEntity(uuid)
        return e as? LivingEntity ?: null
    }

    /**
     * 是否决定逃跑（R196 EntityLivingBase.considerFleeing）：
     * 有攻击者、非亡灵、当前重伤、且攻击者距离 ≤32 时，50% 概率决定逃。
     * 否则清零 hasDecidedToFlee。
     */
    fun considerFleeing(self: Animal, attacker: LivingEntity?) {
        if (attacker == null
            || !isBadlyWounded(self) || self.distanceTo(attacker) > 32.0
        ) {
            hasDecidedToFlee = false
            return
        }
        hasDecidedToFlee = self.random.nextInt(2) == 0
    }

    /**
     * 是否应停止逃跑（R196 EntityLivingBase.considerStopFleeing）：
     * 攻击者消失、或不再重伤、或距离 >40 → 停止并清零 hasDecidedToFlee。
     */
    fun considerStopFleeing(self: Animal, attacker: LivingEntity?): Boolean {
        if (attacker == null || !isBadlyWounded(self)) {
            hasDecidedToFlee = false
            return true
        }
        if (self.distanceTo(attacker) > 40.0) {
            return true
        }
        return false
    }

    companion object {
        private val STATES: MutableMap<Entity, LivestockState> = WeakHashMap()

        fun isLivestock(e: Entity): Boolean =
            e is Cow || e is Pig || e is Sheep || e is Chicken

        fun get(e: Entity): LivestockState = STATES.computeIfAbsent(e) { LivestockState() }

        /**
         * R196 EntityLiving.warnPeersOfAttacker：被攻击时立即通知 8×4×8 内的同类，
         * 把攻击者告诉它们并让它们各自 considerFleeing（重伤+临近者会决定逃跑）。
         */
        fun warnPeersOfAttacker(self: Animal, attacker: LivingEntity?) {
            if (attacker == null) {
                return
            }
            val box = self.boundingBox.inflate(8.0, 4.0, 8.0)
            for (e in self.level().getEntities(self, box) { isLivestock(it) }) {
                if (e == self || e.isRemoved) {
                    continue
                }
                val ps = get(e)
                if (ps.fleeAttackerUUID != null) {
                    continue
                }
                ps.setFleeAttacker(attacker.uuid)
                ps.considerFleeing(e as Animal, attacker)
            }
        }

        // ===================== 共享静态辅助 =====================

        fun isFoodBlock(state: BlockState): Boolean =
            state.`is`(Blocks.GRASS) || state.`is`(Blocks.TALL_GRASS)

        fun isWaterSource(level: Level, pos: BlockPos): Boolean {
            if (level.getFluidState(pos).`is`(Fluids.WATER)) {
                return true
            }
            val bs = level.getBlockState(pos)
            return bs.`is`(Blocks.SNOW) || bs.`is`(Blocks.SNOW_BLOCK) || bs.`is`(Blocks.POWDER_SNOW) || bs.`is`(Blocks.CAULDRON)
        }

        fun isCrowded(a: Animal, x: Int, y: Int, z: Int): Boolean {
            val level = a.level()
            if (!level.canSeeSky(BlockPos(x, y, z))) {
                return true
            }
            val aabb = AABB(
                (x - 2).toDouble(), y - 0.5, (z - 2).toDouble(),
                (x + 2).toDouble(), y + 0.5, (z + 2).toDouble()
            )
            return level.getEntitiesOfClass(LivingEntity::class.java, aabb).size > 2
        }

        private fun clamp(v: Float): Float = v.coerceIn(0.0f, 1.0f)

        // ===================== 每 tick 主逻辑 =====================

        fun tickLogic(s: LivestockState, a: Animal) {
            if (!s.initialized) {
                s.initialized = true
                s.food = 0.8f + a.random.nextFloat() * 0.2f
                s.water = 0.8f + a.random.nextFloat() * 0.2f
                s.freedom = 0.8f + a.random.nextFloat() * 0.2f
                s.manureCountdown = (Math.random() * s.manurePeriod).toInt()
            }

            // 牛最大血量：MITE（R196）设 20（10 颗心），原版仅 10（5 颗心）；猪/羊/鸡与 R196 一致，不改。
            // 独立于 initialized：存档牛加载时 initialized 会被读档置 true，仍须强制把最大血量拉到 20 并补满血。
            if (a is Cow && !s.cowHpDone) {
                a.getAttribute(Attributes.MAX_HEALTH)?.setBaseValue(20.0)
                a.health = a.maxHealth
                s.milk = 100
                s.cowHpDone = true
            }

            if (a.tickCount % 100 == 0) {
                if (a.random.nextInt(10) > 0 && updateWellness(s, a) && !a.isBaby) {
                    ++s.productionCounter
                }
                produceGoods(s, a)
            }

            // 粪肥掉落（仅成年且未濒临饿死）
            if (!a.isBaby) {
                if (!s.isDesperateForFood() && --s.manureCountdown <= 0) {
                    a.spawnAtLocation(ItemStack(ICPMItems.MANURE.get(), 1))
                    s.manureCountdown = s.manurePeriod / 2 + a.random.nextInt(s.manurePeriod)
                }

                // 踩踏：踩在耕地上时降低其湿度
                if (a.onGround()) {
                    val p = a.blockPosition()
                    val x = p.x
                    val y = p.y - 1
                    val z = p.z
                    if (x != s.lastTrampledX || y != s.lastTrampledY || z != s.lastTrampledZ) {
                        s.lastTrampledX = x
                        s.lastTrampledY = y
                        s.lastTrampledZ = z
                        val bs = a.level().getBlockState(BlockPos(x, y, z))
                        if (bs.`is`(Blocks.FARMLAND)) {
                            val moisture = bs.getValue(FarmBlock.MOISTURE)
                            if (moisture > 0) {
                                a.level().setBlock(BlockPos(x, y, z), bs.setValue(FarmBlock.MOISTURE, moisture - 1), 2)
                            }
                        }
                    }
                }
            }

            // ===== 受伤即惊吓（R196 受惊：记录攻击者 + 决定逃跑 + 通知同类）=====
            // 读 LivingEntity.hurtTime（受伤当帧被置正、逐 tick 递减），检测其上升沿即判定"刚受伤"。
            val curHurt = a.hurtTime
            if (curHurt > s.lastHurtTime) {
                s.spook(a.level().gameTime + 400L + a.random.nextInt(400).toLong())
                // R196 EntityAnimal.attackEntityFrom：被攻击 → 记下攻击者、决定是否逃、并警告同类。
                val attacker = a.lastHurtByMob
                if (attacker != null) {
                    s.setFleeAttacker(attacker.uuid)
                    s.considerFleeing(a, attacker)
                    warnPeersOfAttacker(a, attacker)
                }
            }
            s.lastHurtTime = curHurt

            // ===== R196 受惊传染（spook contagion）=====
            // 注：1.20.1 的 Mob 无 isPanicking()（1.21 才加），此处仅以 isSpooked 触发传染。
            if (a.tickCount % 20 == 0) {
                if (s.hasBeenSpookedByOtherAnimal && a.tickCount % 4000 == 0) {
                    s.hasBeenSpookedByOtherAnimal = false
                }
                if (s.isSpooked(a)) {
                    val box = a.boundingBox.inflate(8.0, 4.0, 8.0)
                    for (e in a.level().getEntities(a, box) { isLivestock(it) }) {
                        if (e == a || e.isRemoved) {
                            continue
                        }
                        val other = e as? ICPMLivestock ?: continue
                        if (other.isSpooked()) {
                            continue
                        }
                        if (a.hasLineOfSight(e)) {
                            other.spook(a.level().gameTime + 400L + a.random.nextInt(400).toLong())
                        }
                    }
                }
            }

            // 禁用原版计时下蛋（改由健康产出驱动）；仅 Chicken。
            // TODO(mixin 批)：Chicken.eggTime 为私有字段，需 ICPMChickenAccessor mixin
            // 把它压到 100000；Forge 侧 mixin 批次落地后在此恢复。
        }

        private fun updateWellness(s: LivestockState, a: Animal): Boolean {
            val p = a.blockPosition()
            val x = p.x
            val y = p.y
            val z = p.z
            val benefit = 0.1f
            val penalty = -0.005f

            if (isNearFood(s, a, x, y, z)) {
                s.addFood(benefit)
            } else {
                s.addFood(penalty)
            }

            if (isNearWaterSource(s, a, x, y, z)) {
                s.addWater(benefit)
            } else if (a.level().isRainingAt(p)) {
                s.addWater(benefit / 10.0f)
            } else {
                s.addWater(penalty)
            }

            if (!isCrowded(a, x, y, z)) {
                s.addFreedom(benefit)
            } else {
                s.addFreedom(penalty)
            }

            return s.isWell()
        }

        private fun isNearFood(s: LivestockState, a: Animal, x: Int, y: Int, z: Int): Boolean {
            val level = a.level()
            val h = Math.floor(a.bbHeight.toDouble()).toInt()
            for (dx in -1..1) {
                for (dy in -1..h) {
                    for (dz in -1..1) {
                        if (isFoodBlock(level.getBlockState(BlockPos(x + dx, y + dy, z + dz)))) {
                            return true
                        }
                    }
                }
            }
            return false
        }

        private fun isNearWaterSource(s: LivestockState, a: Animal, x: Int, y: Int, z: Int): Boolean {
            val level = a.level()
            val h = Math.floor(a.bbHeight.toDouble()).toInt()
            for (dx in -1..1) {
                for (dy in -1..h) {
                    for (dz in -1..1) {
                        if (isWaterSource(level, BlockPos(x + dx, y + dy, z + dz))) {
                            return true
                        }
                    }
                }
            }
            return false
        }

        private fun produceGoods(s: LivestockState, a: Animal) {
            if (a is Cow) {
                if (!a.isBaby) {
                    s.milk = s.milk + s.productionCounter
                }
                s.productionCounter = 0
                return
            }
            if (a is Chicken) {
                val featherThreshold = 100
                if (s.productionCounter >= featherThreshold && a.random.nextInt(featherThreshold * 5) == 0) {
                    a.spawnAtLocation(ItemStack(Items.FEATHER, 1))
                    s.productionCounter -= featherThreshold
                    return
                }
                val eggThreshold = 200
                if (s.productionCounter >= eggThreshold && a.random.nextInt(20) == 0) {
                    a.playSound(
                        SoundEvents.CHICKEN_EGG, 1.0f,
                        (a.random.nextFloat() - a.random.nextFloat()) * 0.2f + 1.0f
                    )
                    a.spawnAtLocation(ItemStack(Items.EGG, 1))
                    s.productionCounter -= eggThreshold
                }
                return
            }
            s.productionCounter = 0
        }

        // ===================== NBT 持久化辅助 =====================

        fun writeNbt(s: LivestockState, output: CompoundTag) {
            output.putInt("icpm_food", Math.round(s.food * 1000.0f))
            output.putInt("icpm_water", Math.round(s.water * 1000.0f))
            output.putInt("icpm_freedom", Math.round(s.freedom * 1000.0f))
            output.putInt("icpm_production_counter", s.productionCounter)
            output.putInt("icpm_milk", s.milk)
            output.putInt("icpm_spooked_by_other", if (s.hasBeenSpookedByOtherAnimal) 1 else 0)
        }

        fun readNbt(s: LivestockState, tag: CompoundTag) {
            s.initialized = true
            s.food = if (tag.contains("icpm_food")) tag.getInt("icpm_food") / 1000.0f else 1.0f
            s.water = if (tag.contains("icpm_water")) tag.getInt("icpm_water") / 1000.0f else 1.0f
            s.freedom = if (tag.contains("icpm_freedom")) tag.getInt("icpm_freedom") / 1000.0f else 1.0f
            s.productionCounter = if (tag.contains("icpm_production_counter")) tag.getInt("icpm_production_counter") else 0
            s.milk = if (tag.contains("icpm_milk")) tag.getInt("icpm_milk") else 0
            s.hasBeenSpookedByOtherAnimal = tag.contains("icpm_spooked_by_other") && tag.getInt("icpm_spooked_by_other") != 0
        }
    }
}
