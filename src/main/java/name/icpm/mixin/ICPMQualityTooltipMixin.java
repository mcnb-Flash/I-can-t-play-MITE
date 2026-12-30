package name.icpm.mixin;

import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import java.util.List;

import name.icpm.feature.quality.ICPMQualityClientHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * R196 品质 tooltip（原 ASM HEAD 钩，改 mixin）。
 *
 * <p>本 mixin 只作用于客户端（{@code ITooltipFlag} 为客户端类，服务端永不调用 Item.addInformation）。
 * 故登记在 mixins.icpm.json 的 {@code client} 段，避免专用服务器加载期引用客户端类而崩服。
 */
@Mixin(Item.class)
public abstract class ICPMQualityTooltipMixin {

    @Inject(method = "addInformation", at = @At("HEAD"))
    private void icpm$qualityTooltip(ItemStack stack, World world, List<String> tooltip, ITooltipFlag flag, CallbackInfo ci) {
        ICPMQualityClientHooks.onAddInformation((Item) (Object) this, stack, world, tooltip, flag);
    }
}
