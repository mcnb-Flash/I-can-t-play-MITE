package name.icpm.mixin;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntityFurnace;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import name.icpm.feature.throwable.ICPMThrowables;

/**
 * R196 {@code TileEntityFurnace.smeltItem} 的「黏土球一次最多烧 4 块砖」（{@code TileEntityFurnace.java:295-303}）。
 *
 * <p>原文在正常消耗 1 个输入、产出 1 个砖之后：
 * <pre>
 * if (input.getItem() == Item.clay &amp;&amp; output.getItem() == Item.brick) {
 *     int extra = min(output.getMaxStackSize() - output.stackSize, input.stackSize);
 *     if (extra &gt; 3) extra = 3;
 *     output.stackSize += extra;
 *     input.stackSize -= extra;
 * }
 * </pre>
 * 1.12.2 的 {@code smeltItem()} 是每 tick 烧 1 个（每 200 tick 一次）；在 RETURN 处补上同一段，
 * 即一次熔炼最多把 4 个黏土球变成 4 块 {@code icpm:brick}（输出堆叠上限 8 用 {@code getMaxStackSize()}）。
 *
 * <p>不 {@code @Shadow} 私有字段，改用 {@code IInventory} 公开读写接口，避开生产 SRG 字段名差异。
 */
@Mixin(TileEntityFurnace.class)
public abstract class ICPMFurnaceMixin {

    @Inject(method = "smeltItem", at = @At("RETURN"))
    private void icpm$clayBatchSmelting(CallbackInfo ci) {
        TileEntityFurnace furnace = (TileEntityFurnace) (Object) this;
        ItemStack input = furnace.getStackInSlot(0);
        ItemStack output = furnace.getStackInSlot(2);
        if (input == null || output == null) {
            return;
        }
        if (input.getItem() != Items.CLAY_BALL || output.getItem() != ICPMThrowables.BRICK) {
            return;
        }
        int extra = Math.min(output.getMaxStackSize() - output.getCount(), input.getCount());
        if (extra > 3) {
            extra = 3;
        }
        if (extra > 0) {
            output.grow(extra);
            input.shrink(extra);
            furnace.setInventorySlotContents(0, input.isEmpty() ? ItemStack.EMPTY : input);
            furnace.setInventorySlotContents(2, output);
        }
    }
}
