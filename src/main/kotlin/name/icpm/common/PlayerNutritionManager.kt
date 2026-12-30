package name.icpm.common

import name.icpm.component.NutritionComponent
import name.icpm.network.ICPMNetwork
import name.icpm.network.NutritionSyncPacket
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.ItemStack
import net.minecraftforge.network.PacketDistributor
import java.util.UUID

/**
 * ICPM 营养值管理器（R196 1.6.4 营养系统移植；Forge 1.20.1）。
 *
 * - 每 tick 消耗 1 点蛋白质 / 必需脂肪 / 植物营养素（创造除外，见 [tickNutritionDrain]）；
 * - 营养不良：protein==0 OR phytonutrients==0（回血×0.25、饥饿+50%，见 ICPMFoodStats）；
 * - 营养上限 160000。
 *
 * 与 Fabric 的差异：
 *  - 客户端同步包（NutritionSyncPacket / ServerPlayNetworking）在 1.20.1 暂不接（GUI 显示层后续批次），
 *    [syncToClient] 为 no-op；营养状态服务端权威。
 *  - 持久化改用 [Player.getPersistentData]（Entity 自带、随玩家 NBT 自动落盘），无需 PlayerMixin。
 */
object PlayerNutritionManager {

    val MAX_NUTRITION: Int = NutritionComponent.MAX

    private val playerNutrition: MutableMap<UUID, NutritionComponent> = HashMap()

    private val foodNutrition: MutableMap<String, IntArray> = HashMap()

    init {
        // 数值来源：ICPM R196 Item.java / ItemMeat.java / ItemFood.java / ItemBowl.java
        // 恢复量 = 食物营养等级(nutrition) × 8000（上限 160000 = 20 级）
        // 生肉（ItemMeat：protein = nutrition×8000）
        foodNutrition["minecraft:beef"] = intArrayOf(5 * 8000, 0, 0)
        foodNutrition["minecraft:porkchop"] = intArrayOf(4 * 8000, 0, 0)
        foodNutrition["minecraft:chicken"] = intArrayOf(3 * 8000, 0, 0)
        foodNutrition["minecraft:mutton"] = intArrayOf(3 * 8000, 0, 0)
        foodNutrition["minecraft:rabbit"] = intArrayOf(3 * 8000, 0, 0)
        foodNutrition["minecraft:cod"] = intArrayOf(3 * 8000, 3 * 8000, 0)
        foodNutrition["minecraft:salmon"] = intArrayOf(5 * 8000, 5 * 8000, 0)
        foodNutrition["minecraft:tropical_fish"] = intArrayOf(1 * 8000, 1 * 8000, 0)
        foodNutrition["minecraft:pufferfish"] = intArrayOf(1 * 8000, 0, 0)
        foodNutrition["minecraft:rotten_flesh"] = intArrayOf(1 * 8000, 0, 0)
        foodNutrition["minecraft:spider_eye"] = intArrayOf(1 * 8000, 0, 0)
        // 熟肉
        foodNutrition["minecraft:cooked_beef"] = intArrayOf(10 * 8000, 0, 0)
        foodNutrition["minecraft:cooked_porkchop"] = intArrayOf(8 * 8000, 0, 0)
        foodNutrition["minecraft:cooked_chicken"] = intArrayOf(6 * 8000, 0, 0)
        foodNutrition["minecraft:cooked_mutton"] = intArrayOf(6 * 8000, 0, 0)
        foodNutrition["minecraft:cooked_rabbit"] = intArrayOf(6 * 8000, 0, 0)
        foodNutrition["minecraft:cooked_cod"] = intArrayOf(6 * 8000, 6 * 8000, 0)
        foodNutrition["minecraft:cooked_salmon"] = intArrayOf(10 * 8000, 10 * 8000, 0)
        // 植物类
        foodNutrition["minecraft:carrot"] = intArrayOf(0, 0, 2 * 8000)
        foodNutrition["minecraft:potato"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:beetroot"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["minecraft:apple"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["minecraft:melon_slice"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["minecraft:sweet_berries"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["minecraft:glow_berries"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["minecraft:golden_carrot"] = intArrayOf(0, 0, 2 * 8000)
        // 无营养标记的原版食物
        foodNutrition["minecraft:wheat"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:wheat_seeds"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:baked_potato"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:bread"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:cookie"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:sugar"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:poisonous_potato"] = intArrayOf(0, 0, 0)
        foodNutrition["minecraft:mushroom_stew"] = intArrayOf(0, 0, 0)
        // 特殊 / 混合
        foodNutrition["minecraft:pumpkin_pie"] = intArrayOf(6 * 8000, 0, 6 * 8000)
        foodNutrition["minecraft:golden_apple"] = intArrayOf(4 * 8000, 0, 4 * 8000)
        foodNutrition["minecraft:enchanted_golden_apple"] = intArrayOf(4 * 8000, 0, 4 * 8000)
        foodNutrition["minecraft:egg"] = intArrayOf(1 * 8000, 0, 0)
        foodNutrition["minecraft:beetroot_soup"] = intArrayOf(0, 0, 3 * 8000)
        foodNutrition["minecraft:rabbit_stew"] = intArrayOf(3 * 8000, 0, 3 * 8000)
        foodNutrition["minecraft:honey_bottle"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["minecraft:dried_kelp"] = intArrayOf(0, 0, 1 * 8000)
        // ICPM 新增食物
        foodNutrition["icpm:flour"] = intArrayOf(0, 0, 0)
        foodNutrition["icpm:dough"] = intArrayOf(0, 0, 0)
        foodNutrition["icpm:chocolate"] = intArrayOf(0, 0, 0)
        foodNutrition["icpm:cheese"] = intArrayOf(3 * 8000, 0, 0)
        foodNutrition["icpm:ice_cream"] = intArrayOf(4 * 8000, 0, 0)
        foodNutrition["icpm:sorbet"] = intArrayOf(0, 0, 2 * 8000)
        foodNutrition["icpm:mashed_potato"] = intArrayOf(8 * 8000, 0, 0)
        foodNutrition["icpm:beef_stew"] = intArrayOf(16 * 8000, 0, 16 * 8000)
        foodNutrition["icpm:chicken_soup"] = intArrayOf(10 * 8000, 0, 10 * 8000)
        foodNutrition["icpm:vegetable_soup"] = intArrayOf(0, 0, 6 * 8000)
        foodNutrition["icpm:vegetable_soup_cream"] = intArrayOf(7 * 8000, 0, 7 * 8000)
        foodNutrition["icpm:mushroom_soup_cream"] = intArrayOf(5 * 8000, 0, 0)
        foodNutrition["icpm:pumpkin_soup"] = intArrayOf(0, 0, 2 * 8000)
        foodNutrition["icpm:salad"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["icpm:porridge"] = intArrayOf(0, 0, 2 * 8000)
        foodNutrition["icpm:cereal"] = intArrayOf(2 * 8000, 0, 0)
        foodNutrition["icpm:orange"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["icpm:banana"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["icpm:blueberry"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["icpm:onion"] = intArrayOf(0, 0, 1 * 8000)
        foodNutrition["icpm:worm"] = intArrayOf(1 * 8000, 0, 0)
        foodNutrition["icpm:cooked_worm"] = intArrayOf(1 * 8000, 0, 0)
        foodNutrition["icpm:milk_bowl"] = intArrayOf(1 * 8000, 0, 0)
    }

    fun getNutrition(player: Player): NutritionComponent {
        playerNutrition[player.uuid]?.let { return it }
        val data = player.persistentData
        val n = if (data.contains("IcpmProtein")) {
            NutritionComponent(
                data.getInt("IcpmProtein").coerceIn(0, MAX_NUTRITION),
                data.getInt("IcpmEssentialFats").coerceIn(0, MAX_NUTRITION),
                data.getInt("IcpmPhytonutrients").coerceIn(0, MAX_NUTRITION)
            )
        } else {
            NutritionComponent.DEFAULT
        }
        playerNutrition[player.uuid] = n
        return n
    }

    private fun setNutrition(player: Player, nutrition: NutritionComponent) {
        playerNutrition[player.uuid] = nutrition
        val data = player.persistentData
        data.putInt("IcpmProtein", nutrition.protein)
        data.putInt("IcpmEssentialFats", nutrition.essentialFats)
        data.putInt("IcpmPhytonutrients", nutrition.phytonutrients)
        syncToClient(player)
    }

    /** 客户端 GUI 显示层同步（经 ICPMNetwork 发送 NutritionSyncPacket）。 */
    private fun syncToClient(player: Player) {
        val sp = player as? ServerPlayer ?: return
        val n = playerNutrition[player.uuid] ?: return
        ICPMNetwork.CHANNEL.send(
            PacketDistributor.PLAYER.with { sp },
            NutritionSyncPacket(n.protein, n.essentialFats, n.phytonutrients)
        )
    }

    fun addProtein(player: Player, amount: Int) {
        val current = getNutrition(player)
        setNutrition(player, current.withProtein(current.protein + amount))
    }

    fun addEssentialFats(player: Player, amount: Int) {
        val current = getNutrition(player)
        setNutrition(player, current.withEssentialFats(current.essentialFats + amount))
    }

    fun addPhytonutrients(player: Player, amount: Int) {
        val current = getNutrition(player)
        setNutrition(player, current.withPhytonutrients(current.phytonutrients + amount))
    }

    /** 每 tick 消耗 1 点三维营养（创造除外；R196 decrement）。 */
    fun tickNutritionDrain(player: Player) {
        if (player.level().isClientSide) return
        if (player.abilities.instabuild) return
        val current = getNutrition(player)
        val p = maxOf(0, current.protein - 1)
        val ef = maxOf(0, current.essentialFats - 1)
        val ph = maxOf(0, current.phytonutrients - 1)
        if (p != current.protein || ef != current.essentialFats || ph != current.phytonutrients) {
            setNutrition(player, NutritionComponent(p, ef, ph))
        }
    }

    fun onFoodEaten(player: Player, food: ItemStack) {
        val itemId = BuiltInRegistries.ITEM.getKey(food.item).toString()
        val nutrition = foodNutrition[itemId] ?: return
        addProtein(player, nutrition[0])
        addEssentialFats(player, nutrition[1])
        addPhytonutrients(player, nutrition[2])
    }

    /** 查询食物营养三维 [protein, essentialFats, phytonutrients]（×8000）；无记录返回 null。 */
    fun getFoodNutrition(itemId: String): IntArray? = foodNutrition[itemId]?.clone()
}
