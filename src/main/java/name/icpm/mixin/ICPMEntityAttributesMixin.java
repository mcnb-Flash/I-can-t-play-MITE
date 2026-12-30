package name.icpm.mixin;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.ai.attributes.IAttribute;
import net.minecraft.entity.ai.attributes.IAttributeInstance;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.entityattributes.ICPMEntityAttributes;

/**
 * R196 地基机制④：在 {@code EntityLivingBase.applyEntityAttributes()} 返回后注入，
 * 用 R196 真值覆写 1.12.2 对应实体的属性基值（见 {@link ICPMEntityAttributes}）。
 *
 * <p>选 RETURN 注入（而非 @Overwrite）：保留原版属性注册链（maxHealth/speed/armor/followRange 等），
 * 仅在其后覆盖数值，等价于 R196 各实体 applyEntityAttributes 里 super 之后的 setEntityAttribute(...)。
 *
 * <p>注意：applyEntityAttributes 是单出口 void 方法，RETURN 注入可靠（MixinBooter 的「多 return 不可靠」陷阱不适用）。
 */
@Mixin(EntityLivingBase.class)
public abstract class ICPMEntityAttributesMixin {

    @Inject(method = "applyEntityAttributes", at = @At("RETURN"))
    private void icpm$applyR196Attributes(CallbackInfo ci) {
        ICPMEntityAttributes.apply((EntityLivingBase) (Object) this);
    }
}
