package name.icpm.mixin;

import name.icpm.entity.ai.R196ExtraGoals;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.animal.wolf.Wolf;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 其余独有 AI 的挂载与出生点/敌对状态持久化：
 * <ul>
 *   <li>{@code EntityHorse.java:107} → {@code EntityAIAvoidPotentialPredators}(priority 2, speed 1.05)</li>
 *   <li>{@code EntitySnowman.java:48} → {@code EntityAIMoveToRepairItem}(priority 2；避火已占 2，故置 3)</li>
 *   <li>{@code EntityWolf.java:90} → {@code EntityAITargetIfHostileToPlayers}(targetTasks priority 3)</li>
 *   <li>{@code EntityWitch.java:70-71} → {@code EntityAIWanderBackToSpawnPoint} + {@code EntityAIWitchRoaming}
 *       （官方同为 priority 3；1.21 GoalSelector 同优先级会替换，故拆 3 / 4）</li>
 * </ul>
 */
@Mixin(Mob.class)
public abstract class ICPMR196ExtraGoalsMixin {

    @Shadow protected GoalSelector goalSelector;
    @Shadow protected GoalSelector targetSelector;

    @Unique private BlockPos icpm$spawnPos;
    @Unique private boolean icpm$hostileToPlayers;
    @Unique private boolean icpm$witchAlly;

    @Inject(method = "registerGoals", at = @At("TAIL"))
    private void icpm$registerExtraGoals(CallbackInfo ci) {
        Mob self = (Mob) (Object) this;
        icpm$spawnPos = self.blockPosition();
        if (self instanceof Horse horse) {
            this.goalSelector.addGoal(2,
                    new R196ExtraGoals.AvoidPotentialPredatorsGoal(horse, 1.05f));
        } else if (self instanceof Villager villager) {
            // R196 EntityVillager.java:102：priority 2, speed 0.6（此处置 1 以免被避火替换）
            this.goalSelector.addGoal(1,
                    new R196ExtraGoals.AvoidPotentialPredatorsGoal(villager, 0.6f));
        } else if (self instanceof SnowGolem snowman) {
            this.goalSelector.addGoal(3,
                    new R196ExtraGoals.RepairItemSeekGoal(snowman, 1.0f));
        } else if (self instanceof Witch witch) {
            this.goalSelector.addGoal(3,
                    new R196ExtraGoals.WanderBackToSpawnGoal(witch, 1.0f, () -> icpm$spawnPos));
            this.goalSelector.addGoal(4,
                    new R196ExtraGoals.WitchRoamingGoal(witch, () -> icpm$spawnPos));
        } else if (self instanceof Wolf wolf) {
            this.targetSelector.addGoal(3,
                    new R196ExtraGoals.TargetIfHostileToPlayersGoal(
                            wolf, () -> icpm$hostileToPlayers || icpm$witchAlly || wolf.isAngry(), 16.0));
        }
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void icpm$saveExtraState(ValueOutput output, CallbackInfo ci) {
        if (icpm$spawnPos != null) {
            output.putIntArray("mite_spawn_pos", new int[]{
                    icpm$spawnPos.getX(), icpm$spawnPos.getY(), icpm$spawnPos.getZ()});
        }
        output.putBoolean("hostile_to_players", icpm$hostileToPlayers);
        output.putBoolean("is_witch_ally", icpm$witchAlly);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void icpm$readExtraState(ValueInput input, CallbackInfo ci) {
        input.getIntArray("mite_spawn_pos").ifPresent(arr -> {
            if (arr.length == 3) {
                icpm$spawnPos = new BlockPos(arr[0], arr[1], arr[2]);
            }
        });
        icpm$hostileToPlayers = input.getBooleanOr("hostile_to_players", false);
        icpm$witchAlly = input.getBooleanOr("is_witch_ally", false);
    }
}
