package name.icpm

import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraftforge.registries.DeferredRegister
import net.minecraftforge.registries.ForgeRegistries
import net.minecraftforge.registries.RegistryObject

/**
 * ICPM 自定义状态效果（Forge 1.20.1 DeferredRegister）。
 *
 * 女巫诅咒 / 女巫低吟：R196 用「单一 MobEffect + amplifier 变体」编码 16 类诅咒，
 * 二者同构但持独立效果 id（低吟可与普通诅咒并存、不可被去咒药水解除）。
 * 每 tick 应用（用于持续检查并刷新）。
 *
 * 营养不良：R196 无对应 MobEffect（1.6.4 仅为 HUD 标记），Fabric 侧以 HARMFUL 效果作
 * HUD 图标/tooltip 显示（惩罚本身在 ICPMFoodStats.tick 的饥饿乘数与回血衰减中实现）。
 * 颜色 0x8B4513 与 Fabric 一致；贴图 assets/icpm/textures/mob_effect/malnutrition.png 已同步。
 */
object ICPMEffects {

    val MOB_EFFECTS: DeferredRegister<MobEffect> = DeferredRegister.create(ForgeRegistries.MOB_EFFECTS, ICPM.MOD_ID)

    val WITCH_CURSE: RegistryObject<MobEffect> = MOB_EFFECTS.register("witch_curse") { WitchCurseEffect() }

    val WITCH_WHISPER: RegistryObject<MobEffect> = MOB_EFFECTS.register("witch_whisper") { WitchWhisperEffect() }

    /** 营养不良（HUD 显示用；惩罚在 ICPMFoodStats/PlayerNutritionManager 内实现）。 */
    val MALNUTRITION: RegistryObject<MobEffect> = MOB_EFFECTS.register("malnutrition") { MalnutritionEffect() }

    class WitchCurseEffect : MobEffect(MobEffectCategory.HARMFUL, 0x4B0082) {
        override fun isDurationEffectTick(tickCount: Int, amplifier: Int): Boolean = true
    }

    class WitchWhisperEffect : MobEffect(MobEffectCategory.HARMFUL, 0x3A0066) {
        override fun isDurationEffectTick(tickCount: Int, amplifier: Int): Boolean = true
    }

    class MalnutritionEffect : MobEffect(MobEffectCategory.HARMFUL, 0x8B4513) {
        override fun isDurationEffectTick(tickCount: Int, amplifier: Int): Boolean = true
    }
}
