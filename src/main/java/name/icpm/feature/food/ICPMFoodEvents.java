package name.icpm.feature.food;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerLoggedInEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent.PlayerRespawnEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import name.icpm.net.ICPMNetwork;
import name.icpm.net.ICPMPacketFoodSync;

/**
 * 营养账本的生命周期与同步。
 *
 * <p><b>初始化</b>：R196 {@code FoodStats} 构造时 {@code satiation = nutrition = getNutritionLimit()}
 * （{@code FoodStats.java:26-29}），1.12.2 的 {@code FoodStats} 是写死的 {@code foodLevel = 20,
 * foodSaturationLevel = 5.0F}，与"营养上限随等级"冲突。新玩家第一次登录时按上限填满。
 *
 * <p><b>同步</b>：每 20 tick 把 protein / fats / phyto / 胰岛素档推给客户端，
 * 让 {@code canIngest} 在客户端也判得准（否则会出现"点了没反应/回弹"）。
 */
public class ICPMFoodEvents {

    /** 同步间隔（tick）。R196 是数据变化时发，这里用固定节拍省掉变更检测。 */
    private static final int SYNC_INTERVAL = 20;

    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        EntityPlayer player = event.player;
        if (player.world.isRemote || !(player instanceof EntityPlayerMP)) {
            return;
        }
        tickBowStrain(player);
        if (player.ticksExisted % SYNC_INTERVAL != 0) {
            return;
        }
        ICPMNetwork.CHANNEL.sendTo(new ICPMPacketFoodSync(player), (EntityPlayerMP) player);
    }

    /**
     * R196 {@code EntityPlayerMP.java:691-693}：正在拉弓时每 tick
     * {@code addHungerServerSide(0.01f * 耐力附魔系数)}。
     *
     * <p>原文条件是 {@code itemInUse != null && itemInUse.getItem() instanceof ItemBow}，
     * 1.12.2 对应 {@code isHandActive() && getActiveItemStack()}。原文<b>不</b>判断是否已经拉满，
     * 只要在"使用中"就一直扣，所以这里也不加蓄力判断。
     */
    private static void tickBowStrain(EntityPlayer player) {
        if (!player.isHandActive()) {
            return;
        }
        if (!(player.getActiveItemStack().getItem() instanceof net.minecraft.item.ItemBow)) {
            return;
        }
        player.addExhaustion(0.01F
                * name.icpm.feature.enchantment.ICPMEnchantmentEffects.enduranceHungerModifier(player));
    }

    @SubscribeEvent
    public void onLoggedIn(PlayerLoggedInEvent event) {
        EntityPlayer player = event.player;
        if (player.world.isRemote) {
            return;
        }
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        boolean fresh = !persisted.hasKey("ICPMMiteFood");
        if (fresh) {
            int limit = ICPMNutrition.getNutritionLimit(player);
            player.getFoodStats().setFoodLevel(limit);
            player.getFoodStats().setFoodSaturationLevel(limit);
            ICPMNutrition.logState(player, "首次登录");
        } else {
            ICPMNutrition.logState(player, "登录");
        }
        if (player instanceof EntityPlayerMP) {
            ICPMNetwork.CHANNEL.sendTo(new ICPMPacketFoodSync(player), (EntityPlayerMP) player);
        }
    }

    @SubscribeEvent
    public void onRespawn(PlayerRespawnEvent event) {
        EntityPlayer player = event.player;
        if (player.world.isRemote || !(player instanceof EntityPlayerMP)) {
            return;
        }
        ICPMNetwork.CHANNEL.sendTo(new ICPMPacketFoodSync(player), (EntityPlayerMP) player);
    }

    /** 死亡克隆（换维度/重生）后补发一次，避免客户端还挂着上一具躯体的营养状态。 */
    @SubscribeEvent
    public void onClone(PlayerEvent.Clone event) {
        EntityPlayer player = event.getEntityPlayer();
        if (player.world.isRemote || !(player instanceof EntityPlayerMP)) {
            return;
        }
        ICPMNetwork.CHANNEL.sendTo(new ICPMPacketFoodSync(player), (EntityPlayerMP) player);
    }
}
