package name.icpm.common

import name.icpm.ICPM
import name.icpm.ICPMEffects
import name.icpm.common.ICPMDevMode
import name.icpm.common.ICPMFuelValues
import name.icpm.curse.ICPMCurse
import name.icpm.curse.ICPMCurseManager
import name.icpm.curse.WitchSummonManager
import name.icpm.item.ICPMBuckets
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.nbt.CompoundTag
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.world.Difficulty
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.animal.Chicken
import net.minecraft.world.entity.animal.Sheep
import net.minecraft.world.entity.animal.Wolf
import net.minecraft.world.entity.monster.Witch
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.FlintAndSteelItem
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.ChestBlock
import net.minecraftforge.event.TickEvent
import net.minecraftforge.event.entity.living.LivingDeathEvent
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent
import net.minecraftforge.event.entity.living.LivingHurtEvent
import net.minecraftforge.event.entity.player.PlayerEvent
import net.minecraftforge.event.entity.player.PlayerInteractEvent
import net.minecraftforge.event.entity.player.SleepingTimeCheckEvent
import net.minecraftforge.event.furnace.FurnaceFuelBurnTimeEvent
import net.minecraftforge.event.RegisterCommandsEvent
import net.minecraftforge.event.server.ServerStartedEvent
import net.minecraftforge.eventbus.api.Event
import net.minecraftforge.eventbus.api.SubscribeEvent
import net.minecraftforge.fml.common.Mod

/**
 * ICPM Forge 事件接线（1.20.1）——把各系统的每 tick / 进食 / 女巫死亡·受伤逻辑挂到 Forge 事件总线。
 *
 * 覆盖：诅咒引擎 / 女巫召狼 / 胰岛素抵抗 的服务端 tick；饱食度 + 营养 的玩家 tick 与进食；
 * 女巫死亡解咒 / 召狼清理；女巫被玩家打伤登记召狼。
 */
@Mod.EventBusSubscriber(modid = ICPM.MOD_ID)
object ICPMForgeEvents {

    @SubscribeEvent
    fun onServerTick(event: TickEvent.ServerTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        ICPMCurseManager.onServerTick(event.server)
        WitchSummonManager.onServerTick(event.server)
        ICPMInsulinResistance.onServerTick(event.server)
        ICPMWorldEvil.onServerTick(event.server)
        BurningCookingHandler.onServerTick(event.server)
    }

    /** R196：难度锁死困难（dev 模式除外）。服务端启动后一次性强制，避免每 tick 写档/广播。 */
    @SubscribeEvent
    fun onServerStarted(event: ServerStartedEvent) {
        if (ICPMDevMode.isEnabled()) return
        event.server.setDifficulty(Difficulty.HARD, true)
    }

    /**
     * R196 白天小睡：允许白天躺下睡觉。
     * Fabric 侧注入 BedRule$Rule.test（1.21 独有类）；1.20.1 无该结构，
     * 白昼判定实为 ServerPlayer.startSleepInBed 内的
     * ForgeEventFactory.fireSleepingTimeCheck → SleepingTimeCheckEvent（DEFAULT 时回落 !isDay()）。
     * 白天(<13000)置 ALLOW；地狱/末地床爆炸由 BedBlock.use 的 canSetSpawn 先行拦截（等价 NEVER 规则，不受影响）。
     */
    @SubscribeEvent
    fun onSleepingTimeCheck(event: SleepingTimeCheckEvent) {
        val level = event.entity.level()
        if (level.getDayTime() % 24000L < 13000L) {
            event.result = Event.Result.ALLOW
        }
    }

    @SubscribeEvent
    fun onFurnaceFuel(event: FurnaceFuelBurnTimeEvent) {
        // R196 燃料表：仅在明确给定 > 0 的条目上覆盖原版（其余保持原版/Forge 默认值）。
        val t = ICPMFuelValues.burnTime(event.itemStack)
        if (t > 0) event.burnTime = t
    }

    /** 诅咒：无法开启箱子（CANNOT_OPEN_CHESTS）—— R196 BlockChest 语义。用 RightClickBlock 事件，避免依赖版本易变的 useWithoutItem。 */
    @SubscribeEvent
    fun onRightClickBlock(event: PlayerInteractEvent.RightClickBlock) {
        if (event.level.isClientSide) return
        val state = event.level.getBlockState(event.pos)
        if (state.block is ChestBlock
            && ICPMCurseManager.isCursed(event.entity, ICPMCurse.CANNOT_OPEN_CHESTS, true)) {
            event.isCanceled = true
        }
    }

    /** R196 打火石右键动物点燃 6 秒（Chicken / 未剪毛 Sheep / Wolf）。用 EntityInteract 事件，避免依赖版本易变的 Player.interactOn。 */
    @SubscribeEvent
    fun onEntityInteract(event: PlayerInteractEvent.EntityInteract) {
        if (event.level.isClientSide) return
        val player = event.entity
        val stack = player.getItemInHand(event.hand)
        if (stack.item !is FlintAndSteelItem) return
        val entity = event.target
        val ignite = entity is Chicken
                || (entity is Sheep && !entity.isSheared)
                || entity is Wolf
        if (ignite) {
            entity.setRemainingFireTicks(6 * 20)
            event.isCanceled = true
            event.cancellationResult = InteractionResult.SUCCESS
        }
    }

    @SubscribeEvent
    fun onPlayerLoggedOut(event: PlayerEvent.PlayerLoggedOutEvent) {
        ICPMWorldEvil.onPlayerDisconnect(event.entity as ServerPlayer)
        ICPMWorkbenchCraft.cancelByUuid(event.entity.uuid)
    }

    /**
     * Task #1：玩家进服时按当前 ICPM 等级校正血量/饱食上限。
     * 这是 addExperience 之外的兜底——新玩家（等级 0）与老玩家（已存等级）都需要把
     * 默认 20 点上限压到 ICPM 的 6~20 区间；重生也走此处（重生未必触发 XP 变化）。
     */
    @SubscribeEvent
    fun onPlayerLoggedIn(event: PlayerEvent.PlayerLoggedInEvent) {
        PlayerStatsManager.updatePlayerStats(event.entity)
    }

    /** Task #1：重生后重新校正上限（重生可能换玩家对象，属性虽随 NBT 带回，但显式校正更稳）。 */
    @SubscribeEvent
    fun onPlayerRespawn(event: PlayerEvent.PlayerRespawnEvent) {
        PlayerStatsManager.updatePlayerStats(event.entity)
        ICPMWorkbenchCraft.cancelByUuid(event.entity.uuid)
    }

    /** 换维度/重生时清空工作台合成状态，防止 startTick 跨世界残留 */
    @SubscribeEvent
    fun onPlayerChangedDimension(event: PlayerEvent.PlayerChangedDimensionEvent) {
        ICPMWorkbenchCraft.cancelByUuid(event.entity.uuid)
    }

    /** R196 饱食度跨重生/维度切换存活：ICPMFoodStats 用 WeakHashMap 按玩家对象缓存，
     *  重生/换维度会新建玩家对象导致状态丢失；此处经临时 CompoundTag 把旧状态搬到新玩家。 */
    @SubscribeEvent
    fun onPlayerClone(event: PlayerEvent.Clone) {
        val tag = CompoundTag()
        ICPMFoodStats.save(event.original, tag)
        ICPMFoodStats.load(event.entity, tag)
    }

    @SubscribeEvent
    fun onPlayerTick(event: TickEvent.PlayerTickEvent) {
        if (event.phase != TickEvent.Phase.END) return
        val player = event.player
        if (player.level().isClientSide) return
        ICPMFoodStats.tick(player)
        PlayerNutritionManager.tickNutritionDrain(player)

        // ===== 移植自 Fabric PlayerMixin（1.20.1 无 Player mixin，走事件总线）=====
        // 营养不良 HUD 效果施加/移除：蛋白或植物营养素归零时附加（每 tick 刷新 600 tick=30s 模拟无限）。
        // 效果本身不施加惩罚（惩罚在 ICPMFoodStats 的饥饿乘数与回血衰减中按 isMalnourished() 实现），仅作 HUD 显示。
        // 注意：1.20.1 的 hasEffect/removeEffect/MobEffectInstance 构造器均收原始 MobEffect
        // （Holder 重载为 1.20.2+；1.21 Fabric 侧用 Holder，勿照搬）。
        if (PlayerNutritionManager.getNutrition(player).isMalnourished()) {
            player.addEffect(MobEffectInstance(ICPMEffects.MALNUTRITION.get(), 600, 0, true, true, true))
        } else if (player.hasEffect(ICPMEffects.MALNUTRITION.get())) {
            player.removeEffect(ICPMEffects.MALNUTRITION.get())
        }

        // ICPM 营养不良提示（1.6.4 客户端 is_malnourished 标记）：每 400 游戏刻（20 现实秒）actionbar 一次
        if (PlayerNutritionManager.getNutrition(player).isMalnourished() && player.tickCount % 400 == 0) {
            player.displayClientMessage(Component.translatable("message.icpm.malnourished"), true)
        }

        // R196 忠实移植（EntityPlayerMP.tickPlayerInventory）：玩家浸入水中且背包带岩浆桶 →
        // 整桶嘶嘶冷却成石桶（每个岩浆桶独立转换），节流每 8 tick 一次；仅服务端。
        if (player.isAlive && player.isInWater && (player.tickCount and 0b111) == 0) {
            val inventory = player.inventory
            var any = false
            for (i in 0 until inventory.containerSize) {
                val slot = inventory.getItem(i)
                if (slot.isEmpty) continue
                val stone = ICPMBuckets.stoneBucketFromLavaBucket(slot.item) ?: continue
                inventory.setItem(i, ItemStack(stone, 1))
                any = true
            }
            if (any && player is ServerPlayer) {
                val serverLevel = player.level() as ServerLevel
                val p = player.position()
                serverLevel.sendParticles(ParticleTypes.CLOUD, p.x, p.y + 1.2, p.z, 6, 0.2, 0.4, 0.2, 0.02)
                serverLevel.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.0f, 0.7f)
            }
        }
    }

    @SubscribeEvent
    fun onItemUseFinish(event: LivingEntityUseItemEvent.Finish) {
        val player = event.entity as? ServerPlayer ?: return
        val stack = event.item
        // isEdible 而非 foodProperties 字段：R196ConsumableItemsForgeMixin 经 getFoodProperties()
        // 注入了种子/地狱疣/糖/蛋，字段本身仍为 null
        if (!stack.isEdible) return // 仅食物（喝药/用桶等不走饱食营养）
        ICPMFoodStats.onFoodEaten(player, stack)
        PlayerNutritionManager.onFoodEaten(player, stack)
        ICPMInsulinResistance.onFoodEaten(player, stack)
        // R196 独有/差异的食物效果（chicken / rotten_flesh / spider_eye 中毒）
        ICPMFoodProperties.applyR196FoodEffects(player, stack)
    }

    @SubscribeEvent
    fun onLivingDeath(event: LivingDeathEvent) {
        val witch = event.entity as? Witch ?: return
        ICPMCurseManager.removeForWitch(witch)
        WitchSummonManager.onWitchRemoved(witch)
    }

    @SubscribeEvent
    fun onLivingHurt(event: LivingHurtEvent) {
        val witch = event.entity as? Witch ?: return
        val attacker = event.source.entity as? ServerPlayer ?: return
        WitchSummonManager.onWitchHurtByPlayer(witch, attacker)
    }

    @SubscribeEvent
    fun onRegisterCommands(event: RegisterCommandsEvent) {
        ICPMCommands.register(event.dispatcher)
    }
}
