package name.icpm.net;

import io.netty.buffer.ByteBuf;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;

import name.icpm.feature.food.ICPMNutrition;

/**
 * 营养账本 → 客户端。
 *
 * <p>对应 R196 {@code Packet85SimpleSignal(EnumSignal.malnourished)}（{@code EntityPlayerMP.java:676}）：
 * 传「蛋白质是否归零 / 植化素是否归零 / 胰岛素档位 / 抗性值」。
 * 这里传原始数值而不是位标记——客户端 {@code canIngest} 还要判断「缺这类营养时放行」，
 * 只靠布尔位也能做，但传数值更省事且同样便宜（4 个 int）。
 *
 * <p>{@code essential_fats} R196 的 canIngest 不看，但 HUD 效果栏要显示，一并带上。
 */
public class ICPMPacketFoodSync implements IMessage {

    public int protein;
    public int essentialFats;
    public int phytonutrients;
    public int insulinResistance;
    public byte insulinLevel;

    public ICPMPacketFoodSync() {
    }

    public ICPMPacketFoodSync(EntityPlayer player) {
        this.protein = ICPMNutrition.getProtein(player);
        this.essentialFats = ICPMNutrition.getEssentialFats(player);
        this.phytonutrients = ICPMNutrition.getPhytonutrients(player);
        this.insulinResistance = ICPMNutrition.getInsulinResistance(player);
        name.icpm.feature.food.ICPMInsulinResistanceLevel level = ICPMNutrition.getInsulinResistanceLevel(player);
        this.insulinLevel = (byte) (level == null ? 0 : level.transmitOrdinal());
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.protein = buf.readInt();
        this.essentialFats = buf.readInt();
        this.phytonutrients = buf.readInt();
        this.insulinResistance = buf.readInt();
        this.insulinLevel = buf.readByte();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.protein);
        buf.writeInt(this.essentialFats);
        buf.writeInt(this.phytonutrients);
        buf.writeInt(this.insulinResistance);
        buf.writeByte(this.insulinLevel);
    }
}
