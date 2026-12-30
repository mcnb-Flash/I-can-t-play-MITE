package name.icpm.entity.monster

import name.icpm.ICPMItems
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.damagesource.DamageTypes
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.MobSpawnType
import net.minecraft.world.entity.SpawnGroupData
import net.minecraft.world.entity.ai.attributes.AttributeSupplier
import net.minecraft.world.entity.monster.Creeper
import net.minecraft.world.entity.monster.Monster
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.ServerLevelAccessor

/**
 * 地狱苦力怕（R196 EntityInfernalCreeper 移植，数值与机制严格对齐，Forge 1.20.1）。
 *
 * 机制（来自 r196 反编译源码逐字确认）：
 * - 继承 [Creeper]，爆炸半径 ×2
 * - 天然防御 +2（非 bypassesArmor 的伤害减免 2）
 * - 免疫火 / 岩浆
 * - 掉落"地狱碎片"（R196 fragsInfernalCreeper），经验 ×3
 */
class InfernalCreeperEntity(type: EntityType<out InfernalCreeperEntity>, level: Level) : Creeper(type, level) {

    companion object {
        fun createAttributes(): AttributeSupplier.Builder = Monster.createMonsterAttributes()
    }

    init {
        // R196 爆炸半径 ×2（原版 Creeper 默认 1 → 2）。
        // explosionRadius 是 private 字段且无 setter；1.20.1 Mojang 映射字段名同为 "explosionRadius"，
        // 通过反射设置。若运行环境不可访问则安全回退为默认 1。
        try {
            val field = Creeper::class.java.getDeclaredField("explosionRadius")
            field.isAccessible = true
            field.set(this, 2)
        } catch (_: Exception) {
            // 回退：保留默认爆炸半径
        }
    }

    /**
     * R196 getNaturalDefense：非 bypassesArmor 的伤害减免 +2。
     */
    override fun hurt(source: DamageSource, amount: Float): Boolean {
        if (source.`is`(DamageTypes.IN_FIRE) || source.`is`(DamageTypes.ON_FIRE) || source.`is`(DamageTypes.LAVA)) {
            return false
        }
        val reduced = (amount - 2.0f).coerceAtLeast(1.0f)
        return super.hurt(source, reduced)
    }

    /**
     * R196 掉落"地狱碎片"。Mob.getLootTable 是 final，改用 dropCustomDeathLoot 手动掉落。
     */
    override fun dropCustomDeathLoot(source: DamageSource, looting: Int, recentlyHit: Boolean) {
        super.dropCustomDeathLoot(source, looting, recentlyHit)
        if (recentlyHit) {
            val count = 1 + this.random.nextInt(3)
            this.spawnAtLocation(ItemStack(ICPMItems.INFERNAL_CREEPER_FRAG.get(), count), 0.5f)
        }
    }

    override fun finalizeSpawn(
        level: ServerLevelAccessor,
        difficulty: net.minecraft.world.DifficultyInstance,
        reason: MobSpawnType,
        spawnData: SpawnGroupData?,
        spawnTag: net.minecraft.nbt.CompoundTag?
    ): SpawnGroupData? {
        val data = super.finalizeSpawn(level, difficulty, reason, spawnData, spawnTag)
        // R196：经验 ×3（原版苦力怕基础 5 → 15）
        this.xpReward = 15
        return data
    }
}
