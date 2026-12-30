package name.icpm.client.render;

import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderSnowball;
import net.minecraft.entity.Entity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * R196 {@code RenderSnowball}（{@code RenderManager.java:280} 用同一个
 * {@code RenderSnowball(Item.slimeBall)} 渲染五色胶质球与砖）的 1.12.2 移植。
 *
 * <p>1.12.2 的 {@code RenderSnowball} 构造时固定一个 {@link Item}，而 MITE 的投掷物需要按
 * 实体状态选图标（砖 / 下界砖、胶球的 5 个子型），故覆写 {@code getStackToRender} 由外部
 * 提供 {@link ItemStack}。贴图来自对应物品模型（由 {@code ICPMItemModels} 注册）。
 */
@SideOnly(Side.CLIENT)
public class RenderICPMThrowable<T extends Entity> extends RenderSnowball<T> {

    private final Function<T, ItemStack> stackProvider;

    public RenderICPMThrowable(RenderManager renderManager, Item item,
                               Function<T, ItemStack> stackProvider) {
        super(renderManager, item, Minecraft.getMinecraft().getRenderItem());
        this.stackProvider = stackProvider;
    }

    @Override
    public ItemStack getStackToRender(T entityIn) {
        return this.stackProvider.apply(entityIn);
    }
}
