package name.icpm.entity.projectile

import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleOptions
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.projectile.ThrowableItemProjectile
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.EntityHitResult
import net.minecraft.world.phys.HitResult
import name.icpm.ICPMItems
import name.icpm.common.ICPMDissolveHelper
import name.icpm.item.GelatinousSphereItem
import kotlin.math.floor

/**
 * R196 EntityGelatinousSphere 移植：投掷出去的凝胶球。
 * 命中生物造成 1 + 类型攻击力 伤害；命中方块可溶解方块。
 */
class GelatinousSphereEntity : ThrowableItemProjectile {

    constructor(type: EntityType<GelatinousSphereEntity>, level: Level) : super(type, level)

    constructor(type: EntityType<GelatinousSphereEntity>, thrower: LivingEntity, level: Level, stack: ItemStack) :
        super(type, thrower, level) {
        setItem(stack)
    }

    constructor(type: EntityType<GelatinousSphereEntity>, x: Double, y: Double, z: Double, level: Level, stack: ItemStack) :
        super(type, x, y, z, level) {
        setItem(stack)
    }

    fun getSubtype(): Int {
        val item = getItem().item
        return if (item is GelatinousSphereItem) item.subtype else 0
    }

    fun getAttackDamage(): Float {
        val item = getItem().item
        return if (item is GelatinousSphereItem) item.attackDamage else 1.0f
    }

    private fun getImpactParticle(): ParticleOptions = when (getSubtype()) {
        1 -> ParticleTypes.ITEM_SLIME
        2 -> ParticleTypes.CRIMSON_SPORE
        3 -> ParticleTypes.ASH
        4 -> ParticleTypes.LARGE_SMOKE
        else -> ParticleTypes.ITEM_SLIME
    }

    override fun getDefaultItem(): Item = ICPMItems.SLIME_SPHERE.get()

    override fun onHitEntity(hitResult: EntityHitResult) {
        super.onHitEntity(hitResult)
        hitResult.entity.hurt(this.damageSources().thrown(this, this.getOwner()), 1.0f + getAttackDamage())
    }

    override fun onHitBlock(hitResult: BlockHitResult) {
        super.onHitBlock(hitResult)
        if (level() !is ServerLevel) return
        val center = hitResult.blockPos
        val area: AABB = AABB(
            center.x - 1.5, center.y - 1.5, center.z - 1.5,
            center.x + 2.5, center.y + 2.5, center.z + 2.5
        )
        val minX = floor(area.minX).toInt(); val minY = floor(area.minY).toInt(); val minZ = floor(area.minZ).toInt()
        val maxX = floor(area.maxX).toInt(); val maxY = floor(area.maxY).toInt(); val maxZ = floor(area.maxZ).toInt()
        for (x in minX..maxX) for (y in minY..maxY) for (z in minZ..maxZ) {
            val p = BlockPos(x, y, z)
            if (ICPMDissolveHelper.getDissolvePeriod(level(), p) >= 0) {
                ICPMDissolveHelper.dissolveBlock(level(), p)
            }
        }
    }

    override fun onHit(hitResult: HitResult) {
        super.onHit(hitResult)
        if (level() !is ServerLevel) return
        val serverLevel = level() as ServerLevel
        val particle = getImpactParticle()
        for (i in 0 until 8) {
            serverLevel.addParticle(particle, x, y, z, 0.0, 0.0, 0.0)
        }
        discard()
    }
}
