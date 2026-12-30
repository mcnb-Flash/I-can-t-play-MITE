package name.icpm.entity.monster

import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.attributes.AttributeSupplier
import net.minecraft.world.level.Level

/**
 * 巨型吸血蝠（R196 EntityGiantVampireBat.java:5-8，空子类 extends EntityVampireBat；
 * `SpawnerAnimals.java:107-109` 在地下世界以 1/6 概率替换吸血蝠）。
 *
 * 行为继承 [VampireBatEntity]，体型与属性在 [name.icpm.entity.ICPMEntities] 中独立注册。
 */
class GiantVampireBatEntity(type: EntityType<out GiantVampireBatEntity>, level: Level) :
    VampireBatEntity(type, level) {

    companion object {
        fun createAttributes(): AttributeSupplier.Builder = VampireBatEntity.createAttributes()
    }
}
