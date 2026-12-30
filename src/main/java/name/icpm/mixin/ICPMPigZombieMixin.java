package name.icpm.mixin;

import name.icpm.feature.mob.ICPMPigZombieHooks;
import net.minecraft.entity.monster.EntityPigZombie;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 僵尸猪灵索敌（原 ASM HEAD 钩，改 mixin）。
 *
 * <p>注入 {@code EntityPigZombie.updateAITasks()}（protected，javap 实测）：未激怒时只在 6 格内发现玩家才结仇，
 * 每 10 tick 扫描一次；已激怒交由原版愤怒逻辑处理（逻辑见 ICPMPigZombieHooks.onUpdateAITasks）。
 */
@Mixin(EntityPigZombie.class)
public abstract class ICPMPigZombieMixin {

    @Inject(method = "updateAITasks", at = @At("HEAD"))
    private void icpm$pigZombieAggro(CallbackInfo ci) {
        ICPMPigZombieHooks.onUpdateAITasks((EntityPigZombie) (Object) this);
    }
}
