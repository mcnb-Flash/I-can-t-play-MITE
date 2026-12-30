package name.icpm.entity.monster

import net.minecraft.core.particles.ParticleTypes
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.Silverfish
import net.minecraft.world.entity.ai.attributes.AttributeSupplier
import net.minecraft.world.level.Explosion
import net.minecraft.world.level.ExplosionDamageCalculator
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.phys.Vec3

/**
 * R196 银鱼的两个独立变体（均继承 Silverfish，不改原版银鱼继承链）：
 * - [CopperspineEntity] ← `EntityCopperspine.java`：命中附加中毒 480 tick（`EntitySilverfish.java:114-115`）
 * - [NetherspawnEntity] ← `EntityNetherspawn.java`：遇水蒸汽/嘶嘶、水伤、死亡爆炸且保留下界岩/石英/金矿
 */
class CopperspineEntity(type: EntityType<out CopperspineEntity>, level: Level) : Silverfish(type, level) {

    companion object {
        fun createAttributes(): AttributeSupplier.Builder = HoarySilverfishEntity.createAttributes()
    }

    override fun doHurtTarget(serverLevel: ServerLevel, target: Entity): Boolean {
        val hit = super.doHurtTarget(serverLevel, target)
        if (hit && target is LivingEntity) {
            target.addEffect(MobEffectInstance(MobEffects.POISON, 480, 0))
        }
        return hit
    }
}

class NetherspawnEntity(type: EntityType<out NetherspawnEntity>, level: Level) : Silverfish(type, level) {

    companion object {
        fun createAttributes(): AttributeSupplier.Builder = HoarySilverfishEntity.createAttributes()
    }

    private var ticksUntilFizz = 0

    override fun tick() {
        val l = level()
        if (l.isClientSide) {
            if (isInWaterOrRain) {
                val count = if (isInWater) 10 else 1
                repeat(count) {
                    l.addParticle(
                        ParticleTypes.CLOUD,
                        x + (random.nextDouble() - 0.5) * bbWidth,
                        y + random.nextDouble() * bbHeight,
                        z + (random.nextDouble() - 0.5) * bbWidth,
                        0.0, 0.0, 0.0
                    )
                }
            }
            l.addParticle(
                ParticleTypes.LARGE_SMOKE,
                x + (random.nextDouble() - 0.5) * bbWidth,
                y + random.nextDouble() * bbHeight,
                z + (random.nextDouble() - 0.5) * bbWidth,
                0.0, 0.0, 0.0
            )
        } else if (isInWaterOrRain && --ticksUntilFizz <= 0) {
            l.playSound(
                // 1.21.11 无 random.fizz，以 LAVA_EXTINGUISH（嘶嘶声）等价表达
                null, x, y, z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE,
                0.7f, 1.6f + (random.nextFloat() - random.nextFloat()) * 0.4f
            )
            ticksUntilFizz = random.nextInt(7) + 2
            if (random.nextInt(if (isInWater) 1 else 4) == 0) {
                hurt((l as ServerLevel).damageSources().drown(), 1.0f)
            }
        }
        super.tick()
    }

    /** R196 EntityNetherspawn.java:38：isHarmedByFire() = false。 */
    override fun hurtServer(serverLevel: ServerLevel, source: DamageSource, amount: Float): Boolean {
        if (source.`is`(DamageTypes.IN_FIRE) || source.`is`(DamageTypes.ON_FIRE)
            || source.`is`(DamageTypes.LAVA) || source.`is`(DamageTypes.FIREBALL)
        ) {
            return false
        }
        return super.hurtServer(serverLevel, source, amount)
    }

    /** R196 EntityNetherspawn.java:53-64：死亡时非潮湿/非熔岩/非雪球/非水伤则爆炸。 */
    override fun die(source: DamageSource) {
        val l = level()
        if (l is ServerLevel && !isInWaterOrRain && !isInLava
            && !source.`is`(DamageTypes.DROWN) && source.entity !is net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball
        ) {
            l.explode(
                this, source,
                object : ExplosionDamageCalculator() {
                    override fun shouldBlockExplode(
                        explosion: Explosion, getter: net.minecraft.world.level.BlockGetter,
                        pos: net.minecraft.core.BlockPos, state: BlockState, power: Float
                    ): Boolean {
                        val b = state.block
                        if (b == Blocks.NETHERRACK || b == Blocks.NETHER_QUARTZ_ORE || b == Blocks.GOLD_ORE) {
                            return true
                        }
                        return super.shouldBlockExplode(explosion, getter, pos, state, power)
                    }
                },
                Vec3(x, y + (bbHeight / 4.0), z), 1.0f, true, Level.ExplosionInteraction.BLOCK
            )
        }
        super.die(source)
    }
}
