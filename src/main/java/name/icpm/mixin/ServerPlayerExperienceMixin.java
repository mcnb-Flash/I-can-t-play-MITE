package name.icpm.mixin;

import name.icpm.common.ICPMExperience;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 经验机制（移植自 MITE R196）：覆盖 ServerPlayer.setExperiencePoints。
 *
 * 背景：`/xp set <数值>`（不带单位时的 points 模式）在 1.21.11 调用的是
 * ServerPlayer.setExperiencePoints（注意它不是 Player 的方法，Player 只有
 * giveExperiencePoints / giveExperienceLevels）。原版该方法会把经验钳为非负、且
 * 不会保留负经验，导致"压到负等级"完全无效——服务端写不进负值、客户端也收不到，
 * HUD 画不出负等级、负等级惩罚也不生效（表现为"完全没有加载"）。
 *
 * 这里改走 ICPM 带符号体系：以"差量"方式调用 addExperience（内部 clamp 到
 * MIN_EXPERIENCE(-800) 并 syncToVanilla 向客户端发包），使 `/xp set -800` 这类
 * 命令能可靠地把玩家压到 -40 级并在客户端显示 "-40"。
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerExperienceMixin {

    /**
     * 拦截原版 setExperiencePoints：以差量方式汇入 ICPM 带符号体系。
     * 用 HEAD + cancellable 而非 @Overwrite，保留原版方法体，避免与其它 mod 注入
     * ServerPlayer.setExperiencePoints 时在类转换期抢占同一锚点导致崩溃。
     */
    @Inject(method = "setExperiencePoints", at = @At("HEAD"), cancellable = true)
    private void icpm$setExperiencePoints(int amount, CallbackInfo ci) {
        ci.cancel();
        Player player = (Player) (Object) this;
        // 以差量方式设置：delta = 目标 - 当前；addExperience 内部 clamp 下限 + 同步客户端，
        // 且 suppressHealing/suppressSound=true，避免"set"语义下误触升级回血/音效。
        ICPMExperience.addExperience(player, amount - player.totalExperience, true, true);
    }

    /**
     * 拦截原版 setExperienceLevels：对应命令 `/xp set <数值>L`（设置等级模式），改走 ICPM 带符号体系。
     * 同样用 HEAD + cancellable 避免跨 mod 注入冲突。
     */
    @Inject(method = "setExperienceLevels", at = @At("HEAD"), cancellable = true)
    private void icpm$setExperienceLevels(int levels, CallbackInfo ci) {
        ci.cancel();
        Player player = (Player) (Object) this;
        int curLevel = ICPMExperience.getExperienceLevel(player.totalExperience);
        // 差量 = 目标等级 - 当前等级；addExperienceLevels 内部已 suppressHealing/suppressSound。
        ICPMExperience.addExperienceLevels(player, levels - curLevel);
    }
}
