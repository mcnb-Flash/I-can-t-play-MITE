package name.icpm.mixin;

import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * R196 {@code EntityAnimalWatcher.java:94-103}：破坏可下落方块上方支撑后，
 * 3×1×3 内近战 AI 的 {@code attackTick} 至少暂停 10 tick，给目标下坠/逃逸窗口。
 */
@Mixin(MeleeAttackGoal.class)
public interface MeleeAttackGoalAccess {
    @Accessor("ticksUntilNextAttack")
    int icpm$getTicksUntilNextAttack();

    @Accessor("ticksUntilNextAttack")
    void icpm$setTicksUntilNextAttack(int ticks);
}
