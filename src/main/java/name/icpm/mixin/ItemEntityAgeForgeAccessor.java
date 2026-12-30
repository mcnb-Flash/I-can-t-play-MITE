package name.icpm.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 暴露 ItemEntity 的 private int age 字段（玩家死亡掉落延长存活用）。 */
@Mixin(ItemEntity.class)
public interface ItemEntityAgeForgeAccessor {
    @Accessor("age")
    int icpm$getAge();

    @Accessor("age")
    void icpm$setAge(int age);
}
