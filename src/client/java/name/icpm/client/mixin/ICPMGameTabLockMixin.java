package name.icpm.client.mixin;

import name.icpm.common.ICPMDevMode;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 创建世界「游戏」标签页：锁定难度与允许作弊按钮的置灰状态。
 *
 * <p>{@code CreateWorldScreen$GameTab} 在构造时为这两个 CycleButton 各注册了一个
 * {@code WorldCreationUiState} 监听器（{@code method_48660} / {@code method_48664}）。每当切换游戏模式等
 * 状态变更触发 {@code onChanged()} 时，这两个监听器会执行
 * {@code button.active = !worldCreator.isHardcore()} 把按钮重新点亮；
 * 虽然 {@code ICPMWorldCreationGateMixin} 仍把状态归一为「困难 / 禁止作弊」，
 * 界面却会亮白误导玩家。
 *
 * <p>此处在这两个监听器尾部再次锁死 {@code active = false}，与
 * {@code ICPMWorldDifficultyGateMixin}（init 时置灰）配合，保证任何次数的模式切换后
 * 按钮仍为不可点的灰黑状态。dev 模式开启时不作限制。
 */
@Mixin(targets = "net.minecraft.client.gui.screens.worldselection.CreateWorldScreen$GameTab")
public class ICPMGameTabLockMixin {

    /** 允许作弊按钮的状态同步监听器：method_48660。 */
    @Inject(
        method = "method_48660(Lnet/minecraft/client/gui/components/CycleButton;"
               + "Lnet/minecraft/client/gui/screens/worldselection/WorldCreationUiState;)V",
        at = @At("TAIL")
    )
    private void icpm$lockAllowCommandsActive(
            CycleButton<?> button, WorldCreationUiState state, CallbackInfo ci) {
        if (!ICPMDevMode.isEnabled()) {
            button.active = false;
        }
    }

    /** 难度按钮的状态同步监听器：method_48664。 */
    @Inject(
        method = "method_48664(Lnet/minecraft/client/gui/components/CycleButton;"
               + "Lnet/minecraft/client/gui/screens/worldselection/WorldCreationUiState;)V",
        at = @At("TAIL")
    )
    private void icpm$lockDifficultyActive(
            CycleButton<?> button, WorldCreationUiState state, CallbackInfo ci) {
        if (!ICPMDevMode.isEnabled()) {
            button.active = false;
        }
    }
}
