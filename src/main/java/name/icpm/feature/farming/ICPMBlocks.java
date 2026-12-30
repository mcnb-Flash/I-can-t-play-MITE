package name.icpm.feature.farming;

import net.minecraft.block.Block;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/**
 * ICPM 自定义方块注册（1.12.2 端首个注册方块）。
 *
 * <p>与 {@link ICPMItems} 同款范式：静态 {@code @SubscribeEvent} 订阅
 * {@link RegistryEvent.Register}{@code <Block>}，由 mod 构造器显式注册到 Forge 事件总线。
 *
 * <p>枯死作物 {@link ICPMDeadCropBlock} 仅由机制内部放置（玩家不可获取），故<b>不注册 ItemBlock</b>。
 * 客户端模型 JSON 已置于 resources，但客户端 {@code ModelLoader} 注册暂未接入 ——
 * 服务端自检测验证仅需注册名就位；完整客户端贴图待后续 "client polish" 批次补齐。
 */
public final class ICPMBlocks {

    public static final ICPMDeadCropBlock DEAD_CROP = new ICPMDeadCropBlock();

    /** R196 {@code Block.onions}（{@code BlockOnion}）：洋葱作物，无物品形式（种子即 {@code icpm:onion}）。 */
    public static final ICPMOnionBlock ONIONS = new ICPMOnionBlock();

    private ICPMBlocks() {
    }

    /** 订阅 RegistryEvent.Register&lt;Block&gt; 注册全部 ICPM 方块。 */
    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        event.getRegistry().register(DEAD_CROP);
        event.getRegistry().register(ONIONS);
    }

    /** 自检用：按注册名查方块是否已注册。 */
    public static boolean isRegistered() {
        return Block.REGISTRY.getObject(new ResourceLocation("icpm", "dead_crop")) == DEAD_CROP;
    }
}
