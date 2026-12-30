package name.icpm.feature.mob;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;

import name.icpm.net.ICPMNetwork;
import name.icpm.net.ICPMPacketVisionDimming;

/**
 * R196 {@code EntityPlayer.vision_dimming}（{@code EntityPlayer.java:162,709,1004,1023} +
 * {@code EntityPlayerMP.java:319-320,371-372,860-865}）的 1.12.2 服务端侧移植。
 *
 * <p>暗影（{@code EntityShadow.java:91}）与夜翼（{@code EntityNightwing.java:81}）命中玩家时
 * 累加该值：暗影 {@code getAmountAfterResistance(2.0, 4)}、夜翼 {@code (1.25, 4)}。</p>
 *
 * <p><b>R196 的真实语义是「服务端只做增量转发，客户端才是权威」</b>，不是简单的服务端衰减：
 * {@code EntityPlayerMP.onUpdateEntity()}（{@code :860-865}）每 tick 检查
 * {@code vision_dimming > 0}，为真就随 {@code Packet8UpdateHealth} 把当前值发给客户端，
 * 然后立刻把服务端字段清零；客户端取更大值覆盖并自己每 tick 衰减 0.01
 * （{@code EntityPlayer.java:709}），每 10 tick 上报一次
 * （{@code EntityClientPlayerMP.java:159-160}），服务端存到
 * {@code vision_dimming_on_client}（{@code NetServerHandler.java:1127}）并持久化
 * （{@code EntityPlayerMP.java:371-372}），下次登录读回来（{@code :319-320}）。</p>
 *
 * <p><b>平台承载</b>：1.12.2 的 {@code Entity.getEntityData()} 顶层不会自动跨存档持久化，
 * 所以服务端临时增量仍挂 {@code getEntityData()} 顶层（R196 每 tick 清零，本就不该持久化），
 * 而 {@code vision_dimming_on_client} 落 {@code EntityPlayer.PERSISTED_NBT_TAG}
 * 下的 {@code ICPMVisionDimming} 子 compound（与营养体系同一套持久化通道）。
 * 「下次登录读回来」用服务端 {@code EntityJoinWorldEvent} 承载：R196 挂在
 * {@code readEntityFromNBT}，1.12.2 该事件在换维度时也会触发，会多注入一次旧值，
 * 已按平台差异记录，未跳过行为。</p>
 */
public final class ICPMVisionDimming {

    private static final String KEY = "icpm_vision_dimming";
    private static final String PERSIST_TAG = "ICPMVisionDimming";
    private static final String KEY_ON_CLIENT = "vision_dimming_on_client";
    /** R196 {@code GuiIngame.java:143}：渲染时上限 0.9，字段本身上限 2.0。 */
    public static final float FIELD_MAX = 2.0F;

    private ICPMVisionDimming() {
    }

    public static float get(EntityPlayer player) {
        return player.getEntityData().getFloat(KEY);
    }

    /** R196 {@code EntityShadow.java:91} / {@code EntityNightwing.java:81} 的累加入口。 */
    public static void add(EntityPlayer player, float amount) {
        if (player == null || player.world.isRemote) {
            return;
        }
        float value = get(player) + amount;
        if (value > FIELD_MAX) {
            value = FIELD_MAX;
        }
        set(player, value);
    }

    /**
     * R196 {@code EntityPlayerMP.java:860-865}：每 tick 把非零增量发给该玩家，发完清零。
     * 客户端侧另有 {@link ICPMVisionDimmingClient#tick()} 负责本地衰减与上报。
     */
    public static void tick(EntityPlayer player) {
        if (player == null || player.world.isRemote) {
            return;
        }
        float value = get(player);
        if (value <= 0.0F) {
            return;
        }
        if (player instanceof EntityPlayerMP) {
            ICPMNetwork.CHANNEL.sendTo(new ICPMPacketVisionDimming(value), (EntityPlayerMP) player);
        }
        set(player, 0.0F);
    }

    /**
     * R196 {@code NetServerHandler.java:1126-1127} + {@code EntityPlayerMP.java:371-372}：
     * 客户端上报值 &lt; 0.2 归零；只有 ≥ 0.2 才写入持久化 NBT（R196 不写则保留旧值）。
     */
    public static void applyClientReport(EntityPlayer player, float value) {
        if (player == null) {
            return;
        }
        float onClient = value < 0.2F ? 0.0F : Math.min(value, FIELD_MAX);
        if (onClient >= 0.2F) {
            data(player).setFloat(KEY_ON_CLIENT, onClient);
        }
    }

    /**
     * R196 {@code EntityPlayerMP.java:319-320}：登录时把持久化的客户端值注入服务端字段，
     * 下一 tick 由 {@link #tick(EntityPlayer)} 发回客户端，视觉状态得以跨会话延续。
     */
    public static void restoreFromClientReport(EntityPlayer player) {
        if (player == null) {
            return;
        }
        NBTTagCompound d = data(player);
        if (d.hasKey(KEY_ON_CLIENT)) {
            set(player, Math.min(d.getFloat(KEY_ON_CLIENT), FIELD_MAX));
        }
    }

    /** 与 {@code ICPMNutrition.data()} 同一套 PERSISTED_NBT_TAG 结构。 */
    private static NBTTagCompound data(EntityPlayer player) {
        NBTTagCompound persisted = player.getEntityData().getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        if (!player.getEntityData().hasKey(EntityPlayer.PERSISTED_NBT_TAG)) {
            player.getEntityData().setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        }
        if (!persisted.hasKey(PERSIST_TAG)) {
            persisted.setTag(PERSIST_TAG, new NBTTagCompound());
        }
        return persisted.getCompoundTag(PERSIST_TAG);
    }

    private static void set(EntityPlayer player, float value) {
        NBTTagCompound data = player.getEntityData();
        data.setFloat(KEY, value);
    }
}
