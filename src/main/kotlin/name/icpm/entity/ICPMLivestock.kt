package name.icpm.entity

import net.minecraft.core.BlockPos
import net.minecraft.world.level.block.state.BlockState

/**
 * MITE 牲畜接口（R196 EntityLivestock 移植，Forge 1.20.1）。
 *
 * 通过该接口，Goal 与挤奶逻辑可访问混入到 Cow/Pig/Sheep/Chicken 上的
 * 生理状态（饥饿 / 口渴 / 拥挤 / 健康 / 奶量）。由各动物类经 Livestock 挂载逻辑
 * 委托实现（跨类状态走独立静态表，见 LivestockState 注释）。
 */
interface ICPMLivestock {

    // ===== 健康（wellness）判定 =====
    fun isWell(): Boolean

    fun isHungry(): Boolean

    fun isVeryHungry(): Boolean

    fun isDesperateForFood(): Boolean

    fun isThirsty(): Boolean

    fun isVeryThirsty(): Boolean

    fun isDesperateForWater(): Boolean

    fun isCrowded(x: Int, y: Int, z: Int): Boolean

    // ===== 状态存取 =====
    fun getFood(): Float

    fun setFood(food: Float)

    fun getWater(): Float

    fun setWater(water: Float)

    fun getFreedom(): Float

    fun setFreedom(freedom: Float)

    // ===== 食物 / 水源判定（供 Goal 的 isValidTarget 使用） =====
    fun isFoodBlock(state: BlockState): Boolean

    fun isWaterSource(pos: BlockPos): Boolean

    // ===== 牛产奶 =====
    fun getMilk(): Int

    fun setMilk(milk: Int)

    // ===== R196 受惊传染（spook） =====
    /** 当前是否处于被惊吓状态（spooked_until 之前）。被攻击动物的邻居会被传染此状态。 */
    fun isSpooked(): Boolean

    /** 被同伴惊吓：把 spooked_until 设为给定世界时间（取较大值）并标记 has_been_spooked_by_other_animal。 */
    fun spook(until: Long)
}
