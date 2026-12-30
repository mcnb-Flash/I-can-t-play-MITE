package name.icpm.mixin;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import name.icpm.feature.mining.ICPMMiningHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 地基机制②（忠实移植，完全接管 getDigSpeed，修复「挖掘没移植」根因）。
 *
 * <p>判决源（R196 EntityPlayer.java:888-962）：闸门（无有效工具→基岩式死方块）、
 * 有效工具速度、效率附魔、急迫/挖掘疲劳、水中/悬空/无食物能量 /5、HARVESTING 等级加成乘数。
 *
 * <p>1.12.2 落点（修复点）：钩到 {@code EntityPlayer.getDigSpeed(IBlockState, BlockPos)} ——
 * 真实挖掘流程（{@code Block.getPlayerRelativeBlockHardness → player.getDigSpeed(state, pos)}）
 * 调用的<b>计算终端</b>。旧实现钩在 1 参版 {@code getDigSpeed(IBlockState)}（仅委托 2 参版），
 * 挖掘流程直接调 2 参版而绕过 1 参版 → 闸门永不被触发。改用 2 参版 + 描述符消除 getDigSpeed 双重载歧义。
 *
 * <p>本钩从 getDestroySpeed 完全重算速度（覆盖而非叠原版 original），见 ICPMMiningHooks.onGetDigSpeed。
 */
@Mixin(EntityPlayer.class)
public abstract class ICPMMiningMixin {

    @Inject(method = "getDigSpeed(Lnet/minecraft/block/state/IBlockState;Lnet/minecraft/util/math/BlockPos;)F",
            at = @At("RETURN"), cancellable = true)
    private void icpm$applyMining(IBlockState state, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        cir.setReturnValue(ICPMMiningHooks.onGetDigSpeed(
                (EntityPlayer) (Object) this, cir.getReturnValueF(), state, pos));
    }
}
