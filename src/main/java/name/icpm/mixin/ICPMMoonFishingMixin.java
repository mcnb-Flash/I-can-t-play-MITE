package name.icpm.mixin;

import org.spongepowered.asm.mixin.Mixin;

/**
 * 已停用（2026-11-24 忠实度修复）。
 *
 * <p>原实现在蓝月夜每 tick 把 {@code timeUntilLured} 额外 −2 并夹到 60，
 * 与 {@link FishingBiteRateMixin} 的蓝月 factor=1.0（回到 1.21 最快基线）叠加，
 * 造成 R196 无出处的双重加速。R196 `EntityFishHook.java:180-182` 蓝月只是把
 * {@code chance_in} 固定为 600（最快档），单条路径即可表达；已由
 * {@code FishingBiteRateMixin} 承担，此处不再注入。保留类仅维持 mixin 注册计数稳定。
 */
@Mixin(net.minecraft.world.entity.projectile.FishingHook.class)
public abstract class ICPMMoonFishingMixin {
}
