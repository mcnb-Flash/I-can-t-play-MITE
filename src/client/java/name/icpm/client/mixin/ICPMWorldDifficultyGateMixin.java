package name.icpm.client.mixin;

import name.icpm.common.ICPMDevMode;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.tabs.GridLayoutTab;
import net.minecraft.client.gui.components.tabs.Tab;
import net.minecraft.client.gui.components.tabs.TabNavigationBar;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.world.Difficulty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 创建世界界面：把「难度」锁死为困难并置灰（变黑、不可点），
 * 把「允许作弊」锁死为关并置灰（不可点）；「游戏模式」保持可切换生存/极限。
 *
 * <p>这三个 CycleButton 位于 {@code CreateWorldScreen$GameTab}（{@code TabNavigationBar}
 * 的第 0 个标签页）内部，不是 {@code CreateWorldScreen.children()} 的直接子项，
 * 因此必须经 {@link GridLayoutTab#visitChildren} 遍历才能命中。
 *
 * <p>功能层的兜底分别在 {@code ICPMWorldCreationGateMixin}（参数归一）与
 * {@code ICPMHardDifficultyMixin}（服务端强制困难）；此处负责界面侧灰化，
 * 避免出现「显示可改、实际被拉回」的误导性界面。
 *
 * <p>dev 模式开启时不做任何限制。
 */
@Mixin(CreateWorldScreen.class)
@SuppressWarnings("unchecked")
public class ICPMWorldDifficultyGateMixin {

    @Shadow
    private TabNavigationBar tabNavigationBar;

    @Inject(method = "init", at = @At("TAIL"))
    private void icpm$lockDifficultyAndCommands(CallbackInfo ci) {
        if (ICPMDevMode.isEnabled()) {
            return;
        }
        Tab tab = this.tabNavigationBar.getTabs().get(0);
        if (!(tab instanceof GridLayoutTab gameTab)) {
            return;
        }
        gameTab.visitChildren((AbstractWidget widget) -> {
            if (!(widget instanceof CycleButton<?> button)) {
                return;
            }
            Object value = button.getValue();
            if (value instanceof Difficulty) {
                ((CycleButton<Difficulty>) button).setValue(Difficulty.HARD);
                button.active = false;
            } else if (value instanceof Boolean) {
                ((CycleButton<Boolean>) button).setValue(false);
                button.active = false;
            }
        });
    }
}
