package name.icpm.common

import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.IntegerArgumentType
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer

/**
 * ICPM 指令（R196；Forge 1.20.1，经 RegisterCommandsEvent 注册）：
 * /day —— 输出当前游戏日；/xp —— 查看/设置/增加经验值；/icpmconfig —— 配置开关查询。
 */
object ICPMCommands {

    fun register(dispatcher: CommandDispatcher<CommandSourceStack>) {
        // /day：输出当前游戏日
        dispatcher.register(
            Commands.literal("day").executes { ctx ->
                val player = ctx.source.playerOrException
                // 世界天数 = (dayTime + 4800)/24000 + 1（天数边界落在"游戏日 00:01"）
                val day = (player.level().dayTime + 4800L) / 24000L + 1L
                ctx.source.sendSuccess({ Component.literal("当前游戏日: 第 $day 天") }, false)
                1
            }
        )

        // /xp：输出/设置/增加当前玩家经验值（R196 带符号经验体系）
        dispatcher.register(
            Commands.literal("xp")
                .executes { ctx ->
                    val player = ctx.source.playerOrException
                    val xp = ICPMExperience.getExperience(player)
                    ctx.source.sendSuccess({ Component.literal("You now have $xp experience points") }, false)
                    1
                }
                .then(
                    Commands.literal("set")
                        .then(
                            Commands.argument("amount", IntegerArgumentType.integer()).executes { ctx ->
                                val player = ctx.source.playerOrException
                                val target = IntegerArgumentType.getInteger(ctx, "amount")
                                val cur = ICPMExperience.getExperience(player)
                                ICPMExperience.addExperience(player, target - cur, true, true)
                                val xp = ICPMExperience.getExperience(player)
                                ctx.source.sendSuccess({ Component.literal("You now have $xp experience points") }, false)
                                1
                            }
                        )
                )
                .then(
                    Commands.literal("add")
                        .then(
                            Commands.argument("amount", IntegerArgumentType.integer()).executes { ctx ->
                                val player = ctx.source.playerOrException
                                val amount = IntegerArgumentType.getInteger(ctx, "amount")
                                ICPMExperience.addExperience(player, amount, true, true)
                                val xp = ICPMExperience.getExperience(player)
                                ctx.source.sendSuccess({ Component.literal("You now have $xp experience points") }, false)
                                1
                            }
                        )
                )
        )

        // /icpmconfig <devmode|attackcooldown> status
        dispatcher.register(
            Commands.literal("icpmconfig")
                .then(
                    Commands.literal("devmode")
                        .then(
                            Commands.literal("status").executes { ctx ->
                                val v = ICPMDevMode.isEnabled()
                                ctx.source.sendSuccess(
                                    {
                                        Component.literal(
                                            "[ICPM] dev 模式 = $v（唯一开启方式：JVM 参数 -Dicpm.devMode=true；" +
                                                "游戏内与 config/icpm.json 都无法开启）"
                                        )
                                    }, false
                                )
                                1
                            }
                        )
                )
                .then(
                    Commands.literal("attackcooldown")
                        .then(
                            Commands.literal("on").executes { ctx ->
                                ICPMConfig.setNoAttackCooldown(true)
                                ctx.source.sendSuccess(
                                    { Component.literal("[ICPM] 已启用无攻击速度：近战无视攻击冷却、每击满伤害（noAttackCooldown=true）") },
                                    false
                                )
                                1
                            }
                        )
                        .then(
                            Commands.literal("off").executes { ctx ->
                                ICPMConfig.setNoAttackCooldown(false)
                                ctx.source.sendSuccess(
                                    { Component.literal("[ICPM] 已恢复现代版攻击冷却（noAttackCooldown=false）") },
                                    false
                                )
                                1
                            }
                        )
                        .then(
                            Commands.literal("status").executes { ctx ->
                                val v = ICPMConfig.isNoAttackCooldownEnabled()
                                ctx.source.sendSuccess({ Component.literal("[ICPM] noAttackCooldown=$v") }, false)
                                1
                            }
                        )
                )
        )
    }
}
