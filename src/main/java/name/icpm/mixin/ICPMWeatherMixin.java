package name.icpm.mixin;

import java.util.Random;

import name.icpm.feature.moon.ICPMWeatherHooks;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 血月雷电概率 ×5（原 ASM CALL_REDIRECT，改 mixin @Redirect）。
 *
 * <p>重定向 WorldServer.updateBlocks() 内对 Random.nextInt(I)I 的调用：按 bound 判别，
 * 仅 100000（雷电判定）那一次改为 20000；其余 nextInt 调用原样透传。
 */
@Mixin(WorldServer.class)
public abstract class ICPMWeatherMixin {

    @Redirect(method = "updateBlocks", at = @At(value = "INVOKE", target = "Ljava/util/Random;nextInt(I)I"))
    private int icpm$bloodMoonLightning(Random random, int bound) {
        return ICPMWeatherHooks.onRandomInt(random, bound);
    }
}
