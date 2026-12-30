package name.icpm.feature.livestock.ai;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.RandomPositionGenerator;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.pathfinding.Path;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import name.icpm.feature.livestock.ICPMSpook;

/**
 * R196 {@code EntityAIFleeAttackerOrPanic}：挨打后逃离攻击者；恐慌时乱跑。
 *
 * <p>判决源 {@code EntityAIFleeAttackerOrPanic.java:14-127} 逐行移植：
 * <ul>
 *   <li>{@code getAttacker} = 最近伤害者（{@code getLastHarmingEntity}）；</li>
 *   <li>{@code startPanicking} = {@code rand(100)+100} tick 的恐慌倒计时；</li>
 *   <li>着火或受惊（{@code isSpooked()}）每次判定都刷新恐慌倒计时；</li>
 *   <li>有攻击者时优先 {@code findPathAwayFromXYZ(攻击者, 16, 48, true)} 往反方向跑；
 *       找不到路时按 {@code chance_of_panicking} 转入恐慌并随机找 5×4 内的落点；</li>
 *   <li>恐慌途中卡住或路没了就重新取路（{@code super.startExecuting()}）；</li>
 *   <li>速度 = 基础 + 恐慌时 0.2。</li>
 * </ul>
 *
 * <p>1.12.2 的 {@code EntityAIMovementTask} 对应关系见 {@link ICPMAIMovementTask}。
 * 各畜种构造参数（R196 各实体构造器实证）：
 * 鸡 {@code 1.3 / 0.75}、牛 {@code 1.6 / 0.5}、猪 {@code 1.4 / 0.5}、羊 {@code 1.4 / 0.5}、
 * 狼 {@code 1.0 / 0.0}、马 {@code 1.2 / 0.25}（第三个参数 swim_if_necessary 全为 true）。
 */
public class ICPMAIFleeAttackerOrPanic extends ICPMAIMovementTask {

    private final EntityAnimal animal;
    private final float chanceOfPanicking;
    private int panicCountdown;
    boolean isDonePanicking;

    public ICPMAIFleeAttackerOrPanic(EntityAnimal owner, float movementSpeed, float chanceOfPanicking,
                                     boolean swimIfNecessary) {
        super(owner, movementSpeed, swimIfNecessary);
        this.animal = owner;
        this.chanceOfPanicking = chanceOfPanicking;
    }

    private Entity getAttacker() {
        return ICPMSpook.getLastHarmingEntity(animal);
    }

    public void startPanicking() {
        panicCountdown = animal.getRNG().nextInt(100) + 100;
    }

    public boolean isPanicking() {
        if (animal.isBurning() || ICPMSpook.isSpooked(animal)) {
            startPanicking();
        }
        return panicCountdown > 0;
    }

    @Override
    public boolean shouldExecute() {
        if (isDonePanicking && world.rand.nextInt(10000) == 0) {
            isDonePanicking = false;
        }
        ICPMSpook.considerFleeing(animal);
        return ICPMSpook.hasDecidedToFlee(animal) || isPanicking();
    }

    private Path getRandomPath() {
        Vec3d target = RandomPositionGenerator.findRandomTarget((EntityCreature) animal, 5, 4);
        if (target == null) {
            return null;
        }
        return animal.getNavigator().getPathToXYZ(target.x, target.y, target.z);
    }

    private Path getPathAwayFromAttacker() {
        Entity attacker = getAttacker();
        if (attacker == null) {
            return null;
        }
        Path path = findPathAwayFromXYZ(MathHelper.floor(attacker.posX), MathHelper.floor(attacker.posY),
                MathHelper.floor(attacker.posZ), 16, 48);
        if (path == null) {
            return null;
        }
        ICPMSpook.setFleeing(animal, true);
        ICPMSpook.onFleeing(animal);
        return path;
    }

    @Override
    protected Path getMovementPath() {
        if (isPanicking()) {
            return getRandomPath();
        }
        Path path = getPathAwayFromAttacker();
        if (path == null) {
            if (animal.getRNG().nextFloat() < chanceOfPanicking) {
                startPanicking();
            }
            return getRandomPath();
        }
        return path;
    }

    @Override
    public void startExecuting() {
        if (!isDonePanicking && animal.getRNG().nextFloat() < chanceOfPanicking) {
            startPanicking();
        }
        if (!isPanicking()) {
            isDonePanicking = true;
        }
        super.startExecuting();
    }

    @Override
    public void updateTask() {
        int panicCountdownBefore = panicCountdown;
        if (animal.isBurning()) {
            startPanicking();
        } else if (panicCountdown > 0 && --panicCountdown == 0) {
            isDonePanicking = true;
        }
        if ((panicCountdownBefore == 0 && panicCountdown > 0) || isStuck() || animal.getNavigator().noPath()) {
            super.startExecuting();
        }
    }

    @Override
    public boolean shouldContinueExecuting() {
        ICPMSpook.considerStopFleeing(animal);
        return ICPMSpook.hasDecidedToFlee(animal) || isPanicking();
    }

    @Override
    public void resetTask() {
        ICPMSpook.considerStopFleeing(animal);
        super.resetTask();
    }

    @Override
    protected float getMovementSpeed() {
        return super.getMovementSpeed() + (isPanicking() ? 0.2F : 0.0F);
    }
}
