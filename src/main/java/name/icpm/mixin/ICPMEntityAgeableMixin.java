package name.icpm.mixin;

import net.minecraft.entity.EntityAgeable;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.datasync.DataParameter;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.livestock.ICPMLivestock;

/**
 * 牧场系统：把 R196 的两个 dataWatcher 位挂到所有 {@code EntityAgeable} 上（只对家畜生效），
 * 并拦下"饿急了还继续长大"。
 *
 * <p>判决源 {@code EntityLivestock.java:59-64 entityInit}、{@code :399-405 setGrowingAge}。
 *
 * <p>挂在 {@code EntityAgeable} 而不是 {@code EntityAnimal}，是因为 1.12.2 的
 * {@code EntityAnimal} 自己没有 {@code entityInit}，直接注入父类实现最省事
 * （{@code EntitySheep}、{@code EntityPig} 覆盖了它，但都会调 {@code super}）。
 */
@Mixin(EntityAgeable.class)
public abstract class ICPMEntityAgeableMixin {

    @Inject(method = "entityInit", at = @At("RETURN"))
    private void icpm$registerLivestockData(CallbackInfo ci) {
        EntityAgeable self = (EntityAgeable) (Object) this;
        if (!(self instanceof EntityAnimal)) {
            return;
        }
        // 键按实体类各建一份：1.12.2 的 createKey 用「父类链最近已登记 id + 1」分配，
        // 若统一挂 EntityAnimal.class，第一个键会与先加载的子类自己的键同 id（实测羊是 13），
        // 构造时直接抛 Duplicate id value。详见 ICPMLivestock 字段注释。
        register(self, ICPMLivestock.wellKey(self), (byte) -1);
        register(self, ICPMLivestock.thirstyKey(self), (byte) 0);
        register(self, ICPMLivestock.milkKey(self), 0);
    }

    private static <T> void register(EntityAgeable entity, DataParameter<T> key, T value) {
        entity.getDataManager().register(key, value);
    }

    @Inject(method = "setGrowingAge", at = @At("HEAD"), cancellable = true)
    private void icpm$blockGrowingWhenDesperate(int age, CallbackInfo ci) {
        EntityAgeable self = (EntityAgeable) (Object) this;
        if (!(self instanceof EntityAnimal) || !ICPMLivestock.isLivestock(self)) {
            return;
        }
        EntityAnimal animal = (EntityAnimal) self;
        if (ICPMLivestock.blocksGrowing(animal, animal.getGrowingAge(), age)) {
            ci.cancel();
        }
    }

    /**
     * R196 {@code EntityLivestock.willEat}：血量满、状态却不算好、又不饿的时候拒绝进食。
     *
     * <p>原文注释的意思是"别拿食物糊弄一头只是住得挤的牛"—— 环境差要靠改善环境解决，
     * 靠塞小麦是没用的。这里拦在喂食入口，手上有繁殖物品时才会触发。
     */
    @Inject(method = "processInteract", at = @At("HEAD"), cancellable = true)
    private void icpm$refuseFoodWhenUnwell(EntityPlayer player, EnumHand hand,
                                           CallbackInfoReturnable<Boolean> cir) {
        EntityAgeable self = (EntityAgeable) (Object) this;
        if (!(self instanceof EntityAnimal) || !ICPMLivestock.isLivestock(self)) {
            return;
        }
        EntityAnimal animal = (EntityAnimal) self;
        ItemStack stack = player.getHeldItem(hand);
        if (stack.isEmpty() || !animal.isBreedingItem(stack)) {
            return;
        }
        if (!ICPMLivestock.willEat(animal, animal.getHealth() >= animal.getMaxHealth())) {
            cir.setReturnValue(false);
        }
    }
}
