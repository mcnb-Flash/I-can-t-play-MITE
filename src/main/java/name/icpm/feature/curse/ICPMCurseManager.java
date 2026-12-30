package name.icpm.feature.curse;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Random;
import java.util.UUID;

/**
 * ICPM 诅咒管理器（R196 {@code Curse} 的实体侧状态机，1.12.2）。
 *
 * <p><b>R196 判决源</b>（Curse.java:29-33）：每条诅咒记录 6 个字段 ——
 * {@code cursed_player_username} / {@code cursing_entity_uuid} / {@code time_of_realization} /
 * {@code has_been_realized} / {@code effect_known} / {@code effect_has_already_been_learned}。
 *
 * <p>1.12.2 侧存储：直接写在玩家实体的 NBT（{@code Entity.getEntityData()}）里，
 * 键名与 1.20.1 端一致（便于两端行为对照排查）。
 */
public final class ICPMCurseManager {

    private static final String TAG_ID = "icpm_curse_id";
    private static final String TAG_WITCH = "icpm_curse_witch";
    private static final String TAG_REALIZE_AT = "icpm_curse_realize_at";
    private static final String TAG_REALIZED = "icpm_curse_realized";
    private static final String TAG_KNOWN = "icpm_curse_known";

    /** R196：诅咒施加后立即生效（1.20.1 端 CURSE_DELAY_TICKS 同为 0） */
    public static final long CURSE_DELAY_TICKS = 0L;

    /** R196：女巫远程攻击时 1/4 概率诅咒 */
    public static final int WITCH_CURSE_CHANCE = 4;

    private static final ICPMCurseFoods FOODS = new ICPMCurseFoods();

    private ICPMCurseManager() {
    }

    // ---- 存储读写 ----

    public static void curse(EntityPlayer player, Entity witch, ICPMCurse curse, long delayTicks) {
        if (player == null || curse == null) {
            return;
        }
        NBTTagCompound data = player.getEntityData();
        data.setInteger(TAG_ID, curse.getId());
        if (witch != null) {
            data.setString(TAG_WITCH, witch.getUniqueID().toString());
        }
        long realizeAt = player.world.getTotalWorldTime() + delayTicks;
        data.setLong(TAG_REALIZE_AT, realizeAt);
        data.setBoolean(TAG_REALIZED, delayTicks <= 0);
        data.setBoolean(TAG_KNOWN, false);
    }

    public static void clearCurse(EntityPlayer player) {
        if (player == null) {
            return;
        }
        NBTTagCompound data = player.getEntityData();
        data.removeTag(TAG_ID);
        data.removeTag(TAG_WITCH);
        data.removeTag(TAG_REALIZE_AT);
        data.removeTag(TAG_REALIZED);
        data.removeTag(TAG_KNOWN);
    }

    /** 已生效（到点）的常规诅咒类型；无诅咒返回 null */
    public static ICPMCurse getActiveCurse(EntityPlayer player) {
        if (player == null) {
            return null;
        }
        NBTTagCompound data = player.getEntityData();
        if (!data.hasKey(TAG_ID)) {
            return null;
        }
        if (!data.getBoolean(TAG_REALIZED)) {
            return null; // 尚未到生效时间
        }
        return ICPMCurse.fromId(data.getInteger(TAG_ID));
    }

    /** 已施加但未到生效时间的诅咒（1.20.1 的 pending 概念） */
    public static boolean hasPending(EntityPlayer player) {
        return player != null && player.getEntityData().hasKey(TAG_ID)
                && !player.getEntityData().getBoolean(TAG_REALIZED);
    }

    public static boolean hasAnyCurse(Entity entity) {
        return entity instanceof EntityPlayer && getActiveCurse((EntityPlayer) entity) != null;
    }

    /** 是否中了某类诅咒（R196：需已生效；learnEffect 参数保留以对齐 1.20.1 签名） */
    public static boolean isCursed(Entity entity, ICPMCurse curse, boolean learnEffect) {
        if (!(entity instanceof EntityPlayer)) {
            return false;
        }
        return getActiveCurse((EntityPlayer) entity) == curse;
    }

    /** 诅咒槽是否空闲（R196：同一时刻只能有一条常规诅咒） */
    public static boolean curseSlotFree(EntityPlayer player) {
        return !hasAnyCurse(player) && !hasPending(player);
    }

    public static UUID getCursingWitch(EntityPlayer player) {
        if (player == null) {
            return null;
        }
        NBTTagCompound data = player.getEntityData();
        if (!data.hasKey(TAG_WITCH)) {
            return null;
        }
        try {
            return UUID.fromString(data.getString(TAG_WITCH));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static ICPMCurse getRandomCurse(Random random) {
        return ICPMCurse.getRandom(random);
    }

    /** 诅咒是否与食物相冲（用于 canEat 拦截） */
    public static boolean forbidsFood(EntityPlayer player, net.minecraft.item.ItemStack stack) {
        ICPMCurse active = getActiveCurse(player);
        if (active == null || stack == null) {
            return false;
        }
        switch (active) {
            case CANNOT_EAT_ANIMALS:
                return FOODS.isAnimalFood(stack);
            case CANNOT_EAT_PLANTS:
                return FOODS.isPlantFood(stack);
            case CANNOT_DRINK:
                return FOODS.isDrink(stack);
            default:
                return false;
        }
    }
}
