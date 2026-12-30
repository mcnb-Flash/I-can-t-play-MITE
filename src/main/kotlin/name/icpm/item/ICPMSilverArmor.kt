package name.icpm.item

import name.icpm.ICPMItems
import net.minecraft.world.item.Item

/**
 * 银制盔甲 / 工具检测工具（Forge 1.20.1 移植）。
 *
 * 通过检查 Item 引用判断是否为银盔甲 / 银工具，避免 Mixin / 逻辑中重复列举每个物品。
 */
object ICPMSilverArmor {

    /** 给定的 Item 是否为银制盔甲（头盔 / 胸甲 / 护腿 / 靴子） */
    fun isSilverArmor(item: Item): Boolean =
        item == ICPMItems.SILVER_HELMET.get()
            || item == ICPMItems.SILVER_CHESTPLATE.get()
            || item == ICPMItems.SILVER_LEGGINGS.get()
            || item == ICPMItems.SILVER_BOOTS.get()

    /** 给定的 Item 是否为银制工具（剑 / 镐 / 斧 / 锹 / 锄 / 匕首 / 战锤 / 战斧 / 镰刀 / 鹤嘴锄） */
    fun isSilverTool(item: Item): Boolean =
        item == ICPMItems.SILVER_SWORD.get()
            || item == ICPMItems.SILVER_PICKAXE.get()
            || item == ICPMItems.SILVER_AXE.get()
            || item == ICPMItems.SILVER_SHOVEL.get()
            || item == ICPMItems.SILVER_HOE.get()
            || item == ICPMItems.SILVER_HATCHET.get()
            || item == ICPMItems.SILVER_WAR_HAMMER.get()
            || item == ICPMItems.SILVER_BATTLE_AXE.get()
            || item == ICPMItems.SILVER_SCYTHE.get()
            || item == ICPMItems.SILVER_MATTOCK.get()
}
