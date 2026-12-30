package name.icpm.mixin;

import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.livestock.ICPMSpook;

/**
 * R196 {@code EntityLiving.makeLivingSound}（{@code EntityLiving.java:195-205}）：
 *
 * <pre>
 * if (this.isSpooked() &amp;&amp; this.rand.nextInt(2) == 0 &amp;&amp; (var1 = this.getHurtSound()) != null) {
 *     this.makeSound(var1);
 *     return;
 * }
 * </pre>
 *
 * <p>1.12.2 的 {@code EntityLiving.playLivingSound()} 就是"取 {@code getAmbientSound()} 并按
 * 自身音量/音高播放"，因此在 HEAD 拦下：受惊且掷中 1/2 时改播受伤声并取消原叫声；
 * 受伤声为空则像 R196 一样落回普通叫声。
 *
 * <p>受惊状态只挂在 {@link EntityAnimal}（见 {@link ICPMSpook}），非动物直接放行。
 */
@Mixin(EntityLiving.class)
public abstract class ICPMEntityLivingMixin {

    @Inject(method = "playLivingSound", at = @At("HEAD"), cancellable = true)
    private void icpm$spookedSound(CallbackInfo ci) {
        Object self = this;
        if (!(self instanceof EntityAnimal)) {
            return;
        }
        EntityAnimal animal = (EntityAnimal) self;
        if (!ICPMSpook.isSpooked(animal) || animal.getRNG().nextInt(2) != 0) {
            return;
        }
        ICPMEntityLivingBaseAccessor accessor = (ICPMEntityLivingBaseAccessor) self;
        SoundEvent hurt = accessor.callGetHurtSound(DamageSource.GENERIC);
        if (hurt == null) {
            return;
        }
        animal.playSound(hurt, accessor.callGetSoundVolume(), accessor.callGetSoundPitch());
        ci.cancel();
    }
}
