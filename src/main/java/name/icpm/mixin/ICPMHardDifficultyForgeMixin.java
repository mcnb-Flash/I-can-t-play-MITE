package name.icpm.mixin;

import name.icpm.common.ICPMDevMode;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 服务端强制锁困难：任何对 {@code MinecraftServer.setDifficulty} 的调用都归一为 {@link Difficulty#HARD}，
 * 保证即便通过暂停菜单或其它路径尝试修改，世界难度始终是困难（MITE R196 行为：难度锁死且不可降）。
 *
 * <p>dev 模式开启时不做任何限制。
 */
@Mixin(MinecraftServer.class)
public abstract class ICPMHardDifficultyForgeMixin {

    @ModifyVariable(method = "setDifficulty", at = @At("HEAD"), argsOnly = true, require = 1)
    private Difficulty icpm$forceHard(Difficulty difficulty) {
        if (ICPMDevMode.INSTANCE.isEnabled()) {
            return difficulty;
        }
        return Difficulty.HARD;
    }
}
