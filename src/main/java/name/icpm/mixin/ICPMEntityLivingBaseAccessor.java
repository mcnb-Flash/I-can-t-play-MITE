package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 取用 {@code EntityLivingBase} 的 protected 声音接口（受惊改播受伤声需要）。
 *
 * <p>判决源 {@code EntityLiving.java:195-205}：受惊时用 {@code getHurtSound()} 顶替叫声，
 * 并以实体自身的音量/音高播放。
 */
@Mixin(EntityLivingBase.class)
public interface ICPMEntityLivingBaseAccessor {

    @Invoker("getHurtSound")
    SoundEvent callGetHurtSound(DamageSource source);

    @Invoker("getSoundVolume")
    float callGetSoundVolume();

    @Invoker("getSoundPitch")
    float callGetSoundPitch();
}
