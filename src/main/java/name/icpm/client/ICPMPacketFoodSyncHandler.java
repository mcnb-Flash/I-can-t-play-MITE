package name.icpm.client;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import name.icpm.feature.food.ICPMNutrition;
import name.icpm.net.ICPMPacketFoodSync;

/**
 * 营养账本同步包的客户端处理器。
 *
 * <p><b>必须放在 client 包</b>：1.12.2 的 {@code SideTransformer} 会在专用服务器上拒绝加载任何
 * 引用了 {@code net.minecraft.client.*} 的类（{@code Attempted to load class ... for invalid side SERVER}）。
 * 之前把 Handler 内嵌在 {@code ICPMPacketFoodSync} 里，服务端一 {@code registerMessage} 就类加载崩服。
 *
 * <p>落地对应 R196 的 {@code EntityClientPlayerMP.is_malnourished_in_protein / _phytonutrients}
 * 与 {@code insulin_resistance_level} 客户端副本（{@code ClientPacketHandler.java:1395-1400}）。
 */
@SideOnly(Side.CLIENT)
public class ICPMPacketFoodSyncHandler implements IMessageHandler<ICPMPacketFoodSync, IMessage> {

    @Override
    public IMessage onMessage(ICPMPacketFoodSync message, MessageContext ctx) {
        Minecraft.getMinecraft().addScheduledTask(() -> {
            EntityPlayer player = Minecraft.getMinecraft().player;
            if (player != null) {
                ICPMNutrition.applyClientSync(player, message.protein, message.essentialFats,
                        message.phytonutrients, message.insulinResistance, message.insulinLevel);
            }
        });
        return null;
    }
}
