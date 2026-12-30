package name.icpm.mixin;

import net.minecraft.client.renderer.entity.RenderCow;
import net.minecraft.entity.passive.EntityCow;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.livestock.ICPMLivestock;
import name.icpm.feature.livestock.ICPMLivestockSkins;

/**
 * R196 {@code RenderCow} 按 {@code isWell()} 切换正常/瘦弱贴图
 * （{@code RenderCow.java} 的 {@code getEntityTexture}）。
 *
 * <p>MITE 把"吃不饱、喝不够、住得挤"的动物画成一副瘦骨嶙峋的样子，
 * 这样不用打开任何界面就能看出哪头牲畜需要照顾。
 *
 * <p>贴图取自 MITE 1.6.4 资源包 {@code textures/entity/cow/sick.png}。
 */
@Mixin(RenderCow.class)
public abstract class ICPMRenderCowMixin {

    @Inject(method = "getEntityTexture(Lnet/minecraft/entity/passive/EntityCow;)Lnet/minecraft/util/ResourceLocation;",
            at = @At("HEAD"), cancellable = true)
    private void icpm$sickSkin(EntityCow entity, CallbackInfoReturnable<ResourceLocation> cir) {
        if (ICPMLivestock.isLivestock(entity) && !ICPMLivestock.isWell(entity)) {
            cir.setReturnValue(ICPMLivestockSkins.sickCow());
        }
    }
}
