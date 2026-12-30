package name.icpm.mixin;

import net.minecraft.world.entity.monster.Slime;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * MITE 忠实移植：史莱姆燃烧时不分裂（Forge 1.20.1 适配）。
 *
 * 1.20.1 史莱姆分裂发生在 remove 流程中：当实体死亡且尺寸 > 1 时生成更小的史莱姆。
 * 此处在 remove() HEAD：若史莱姆正在燃烧且尺寸 > 1，先 setSize(1, false) 使分裂条件不成立，
 * 从而不再生成子史莱姆。
 */
@Mixin(Slime.class)
public class SlimeNoFireSplitForgeMixin {

    @Inject(method = "remove", at = @At("HEAD"))
    private void icpm$preventFireSplit(CallbackInfo ci) {
        Slime self = (Slime) (Object) this;
        if (self.isOnFire() && self.getSize() > 1) {
            self.setSize(1, false);
        }
    }
}
