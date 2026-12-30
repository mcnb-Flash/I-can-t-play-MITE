package name.icpm.common

import name.icpm.ICPM
import name.icpm.item.ICPMBucketRules
import net.minecraftforge.event.TickEvent
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod

/**
 * ICPM 桶机制的服务端 tick 钩子（Forge 1.20.1）。
 *
 * 驱动 [ICPMBucketRules.onServerTick]：每服务端 tick 检查待沉降的流动液块，
 * 密闭无可扩散方向时结晶为源头（R196 schedule moving→still 语义）。
 */
@Mod.EventBusSubscriber(modid = ICPM.MOD_ID)
object ICPMBucketEventHandler {

    @SubscribeEvent
    fun onServerTick(event: TickEvent.ServerTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        if (!event.haveTime()) return
        ICPMBucketRules.onServerTick(event.server)
    }
}
