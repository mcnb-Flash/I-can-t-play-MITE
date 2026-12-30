package name.icpm.mixin;

import name.icpm.entity.ICPMLivestock;
import name.icpm.entity.LivestockState;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Cow;

import org.spongepowered.asm.mixin.Mixin;

/**
 * MITE EntityLivestock（R196）核心移植 —— 仅做接口接线（Forge 1.20.1）。
 * 挂到 Cow / Pig / Sheep / Chicken 四个具体类上，使它们实现 ICPMLivestock 接口（薄委托到 LivestockState 静态表）。
 */
@Mixin({Cow.class, Pig.class, Sheep.class, Chicken.class})
public abstract class ICPMLivestockForgeMixin extends Animal implements ICPMLivestock {

    public ICPMLivestockForgeMixin() {
        super(null, null);
    }

    private Entity icpmSelf() {
        return (Entity) (Object) this;
    }

    private Animal icpmSelfAnimal() {
        return (Animal) (Object) this;
    }

    private LivestockState st() {
        return LivestockState.Companion.get(icpmSelf());
    }

    // ===================== 接口实现：健康判定 =====================

    @Override public boolean isWell() { return st().isWell(); }
    @Override public boolean isHungry() { return st().isHungry(); }
    @Override public boolean isVeryHungry() { return st().isVeryHungry(); }
    @Override public boolean isDesperateForFood() { return st().isDesperateForFood(); }
    @Override public boolean isThirsty() { return st().isThirsty(); }
    @Override public boolean isVeryThirsty() { return st().isVeryThirsty(); }
    @Override public boolean isDesperateForWater() { return st().isDesperateForWater(); }

    @Override public boolean isCrowded(int x, int y, int z) {
        return LivestockState.Companion.isCrowded(icpmSelfAnimal(), x, y, z);
    }

    // ===================== 接口实现：状态存取 =====================

    @Override public float getFood() { return st().getFood(); }
    @Override public void setFood(float food) { st().setFood(food); }
    @Override public float getWater() { return st().getWater(); }
    @Override public void setWater(float water) { st().setWater(water); }
    @Override public float getFreedom() { return st().getFreedom(); }
    @Override public void setFreedom(float freedom) { st().setFreedom(freedom); }

    // ===================== 接口实现：食物 / 水源判定 =====================

    @Override public boolean isFoodBlock(net.minecraft.world.level.block.state.BlockState state) {
        return LivestockState.Companion.isFoodBlock(state);
    }

    @Override public boolean isWaterSource(BlockPos pos) {
        return LivestockState.Companion.isWaterSource(icpmSelf().level(), pos);
    }

    // ===================== 接口实现：奶量 =====================

    @Override public int getMilk() {
        Animal self = icpmSelfAnimal();
        return self.isBaby() ? 0 : st().getMilk();
    }

    @Override public void setMilk(int milk) {
        st().setMilk(Math.max(0, Math.min(100, milk)));
    }

    // ===================== 接口实现：受惊传染 =====================

    @Override public boolean isSpooked() { return st().isSpooked(icpmSelf()); }
    @Override public void spook(long until) { st().spook(until); }
}
