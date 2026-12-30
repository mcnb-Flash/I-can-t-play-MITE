package name.icpm.curse;

import name.icpm.ICPM;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * ICPM 女巫诅咒引擎 —— R196 Curse/WorldServer/EntityPlayer 诅咒机制的服务端移植。
 *
 * <p>架构（2026-09-02 按开发者要求调整）：诅咒本体是【单一 MobEffect 状态效果】
 * {@code icpm:witch_curse}（类似夜视/抗火的效果形态），具体诅咒类型为它的【变体】，
 * 以 amplifier = curse.id-1 编码。理由：
 * <ul>
 *   <li>玩家至多一个女巫诅咒 —— 原版效果系统天然保证唯一槽；</li>
 *   <li>效果随玩家 NBT 自动持久化（离线诅咒保留），无需为 active 诅咒另做存档；</li>
 *   <li>检测 = 一次 hasEffect + amplifier 比对（isCursed），各效果点共用同一入口。</li>
 * </ul>
 *
 * <p>R196 机制（忠实映射）：
 * <ul>
 *   <li>施咒：女巫对玩家施咒（{@code WorldServer.addCurse}，携带女巫 UUID + 6000 tick 延迟），
 *       已中咒或有 pending 时拒绝叠加；</li>
 *   <li>realize：到期由 checkCurses 生效 —— 本实现为给玩家施加无限时长
 *       {@code witch_curse}（amplifier 编码变体）；cannot_wear_armor 生效瞬间自动卸掉全身甲；</li>
 *   <li>effect_known：玩家首次触发诅咒效果时学会提示（描述文本）；</li>
 *   <li>解除：杀死施咒女巫（removeCursesForWitch）或饮用去咒药水（lift/removeCursesFromPlayer）。</li>
 * </ul>
 *
 * <p>存储差异（有记录）：R196 诅咒清单存于世界存档，离线玩家诅咒在女巫死亡时同样被移除；
 * 本移植中 pending/元数据（施咒女巫 UUID）随玩家 NBT 保存，active 效果本体由原版效果栈持久化；
 * 女巫死亡仅能移除在线玩家对应诅咒 —— 记录为已知边界。
 */
public final class ICPMCurseManager {

    /** 服务端单条诅咒档案（pending + active 元数据；active 本体在玩家效果槽）。 */
    public static final class CurseEntry {
        public ICPMCurse curse;
        public UUID witchUuid;
        /** realize 目标时刻（服务器世界时间 tick）。 */
        public long realizeAt = -1;
        /** pending→realized（realized 后效果本体已施加，此表仅存元数据）。 */
        public boolean realized;
        /** 玩家是否已"学会"诅咒效果（首次触发后 true）。 */
        public boolean effectKnown;
    }

    private static final String TAG_ID = "icpm_curse_id";
    private static final String TAG_WITCH = "icpm_curse_witch";
    private static final String TAG_REALIZE_AT = "icpm_curse_realize_at";
    private static final String TAG_REALIZED = "icpm_curse_realized";
    private static final String TAG_KNOWN = "icpm_curse_known";

    /**
     * 女巫施咒延迟（R196 EntityWitch.java:330 + WorldServer.addCurse:1501）：
     * 女巫命中后 curse 进入 pending，{@code realizeAt = worldTime + 6000}（5 分钟）才 realize 生效。
     * 忠实恢复 6000（此前误设为 0，投掷即中咒）。
     */
    public static final int CURSE_DELAY_TICKS = 6000;

    private static final Map<UUID, CurseEntry> ENTRIES = new HashMap<>();
    /** 已"学会"的诅咒（玩家 → 诅咒 id 集合）。
     *  R196 的 {@code Curse.effect_known} 是【每条诅咒一个】标志，故这里按诅咒分别记录——
     *  历史实现用"玩家级单标志"，导致玩家触发过任意一条诅咒后，换成别的诅咒也永远不再播报
     *  （表现为"只在第一次进存档时提示过一次"）。 */
    private static final Map<UUID, Set<Integer>> LEARNED = new HashMap<>();
    /** 本次服务端会话内已播报过"当前诅咒"的玩家（重进服务器会自动重播一次）。 */
    private static final Set<UUID> SESSION_CURSE_NOTIFIED = new HashSet<>();

    /** 标记"已学会某条诅咒"，返回是否为【首次】学会（对应 R196 Curse.effect_known）。 */
    private static boolean markLearned(UUID uuid, ICPMCurse curse) {
        return LEARNED.computeIfAbsent(uuid, k -> new HashSet<>()).add(curse.id());
    }

    private ICPMCurseManager() {
    }

    // ==================== 查询（效果本体为准） ====================

    /** 是否正被【任一】女巫诅咒命中（普通 witch_curse 或女巫低吟 witch_whisper 效果）。 */
    public static boolean hasAnyCurse(Entity entity) {
        if (!(entity instanceof LivingEntity le)) {
            return false;
        }
        return le.hasEffect(ICPM.WITCH_CURSE_HOLDER) || le.hasEffect(ICPM.WITCH_WHISPER_HOLDER);
    }

    /** 是否正被普通（非低吟）诅咒命中——效果槽判定。 */
    public static boolean hasRegularCurse(Entity entity) {
        return entity instanceof LivingEntity le && le.hasEffect(ICPM.WITCH_CURSE_HOLDER);
    }

    /** 普通诅咒槽是否空闲（用于女巫再次施咒：低吟诅咒不占普通槽，不阻挡新诅咒）。 */
    public static boolean curseSlotFree(ServerPlayer player) {
        return !hasRegularCurse(player) && !hasPending(player);
    }

    /** 是否被女巫低吟永久诅咒（witch_whisper 独立效果在场）。 */
    public static boolean isWhispered(Entity entity) {
        return entity instanceof LivingEntity le && le.hasEffect(ICPM.WITCH_WHISPER_HOLDER);
    }

    /** 女巫低吟的诅咒类型（读独立效果 amplifier；无则 null）。 */
    public static ICPMCurse getWhisperCurse(Entity entity) {
        if (!(entity instanceof LivingEntity le)) {
            return null;
        }
        MobEffectInstance inst = le.getEffect(ICPM.WITCH_WHISPER_HOLDER);
        return inst == null ? null : ICPMCurse.fromId(inst.getAmplifier() + 1);
    }

    /** 是否正被指定诅咒命中（变体 = amplifier）。effect 检查点以 learnEffect=true 请求时
     *  首次命中发送"学会效果"提示（R196 hasCurse(curse, true)）。
     *  普通诅咒命中或女巫低吟效果命中都视为命中（低吟=独立效果槽，可双诅咒并存）。 */
    public static boolean isCursed(Entity entity, ICPMCurse curse, boolean learnEffect) {
        if (!(entity instanceof LivingEntity le) || le.level().isClientSide()) {
            return false;
        }
        boolean hit = false;
        MobEffectInstance regular = le.getEffect(ICPM.WITCH_CURSE_HOLDER);
        if (regular != null && regular.getAmplifier() + 1 == curse.id()) {
            hit = true;
        }
        if (!hit) {
            MobEffectInstance whisper = le.getEffect(ICPM.WITCH_WHISPER_HOLDER);
            hit = whisper != null && whisper.getAmplifier() + 1 == curse.id();
        }
        if (hit && learnEffect && entity instanceof ServerPlayer player
                && markLearned(player.getUUID(), curse)) {
            player.sendSystemMessage(Component.translatable(curse.descKey()));
        }
        return hit;
    }

    public static boolean isCursed(Entity entity, ICPMCurse curse) {
        return isCursed(entity, curse, false);
    }

    /** 当前生效的诅咒变体（普通优先，其次女巫低吟；无则 null）。 */
    public static ICPMCurse getActive(Entity entity) {
        if (!(entity instanceof LivingEntity le)) {
            return null;
        }
        MobEffectInstance inst = le.getEffect(ICPM.WITCH_CURSE_HOLDER);
        ICPMCurse regular = inst == null ? null : ICPMCurse.fromId(inst.getAmplifier() + 1);
        if (regular != null) {
            return regular;
        }
        return getWhisperCurse(entity);
    }

    /** 是否有尚未 realize 的诅咒（防叠加：R196 hasCursePending）。 */
    public static boolean hasPending(ServerPlayer player) {
        CurseEntry e = ENTRIES.get(player.getUUID());
        return e != null && !e.realized;
    }

    // ==================== 施咒 / realize / 解除 ====================

    /** 女巫对玩家施咒（R196 WorldServer.addCurse 的守卫语义）。
     *  玩家已有【普通】诅咒（含已生效/未生效）时直接拒绝，不再尝试叠加；
     *  女巫低吟的永久诅咒不占普通槽，不阻挡新诅咒（可叠加、不覆盖旧诅咒）。
     *  @param delayTicks &lt;=0 表示立即诅咒（ICPM 调整：不再等待 6000 tick，施咒即生效）。 */
    public static void curse(ServerPlayer player, Entity witch, ICPMCurse curse, int delayTicks) {
        if (witch != null && !witch.isAlive()) {
            return;
        }
        if (!curseSlotFree(player)) {
            return;
        }
        CurseEntry e = new CurseEntry();
        e.curse = curse;
        e.witchUuid = witch == null ? null : witch.getUUID();
        e.realizeAt = ((ServerLevel) player.level()).getGameTime() + Math.max(1, delayTicks);
        e.realized = delayTicks <= 0; // 立即诅咒：无需等 realize
        ENTRIES.put(player.getUUID(), e);
        if (e.realized) {
            applyRealized(player, e);
        }
    }

    /** realize 后施加效果本体 + realize 提示（R196 checkCurses realize + onCurseRealized）。 */
    private static void applyRealized(ServerPlayer player, CurseEntry e) {
        // 施加无限时长诅咒效果（变体 = amplifier）。
        // showIcon=true：让诅咒在 HUD 效果栏可见（此前 false ⇒ 玩家界面上完全看不到自己中了诅咒，
        // 只能靠聊天栏那一条消息，重进存档后更是毫无提示）。
        player.addEffect(new MobEffectInstance(ICPM.WITCH_CURSE_HOLDER, -1,
                e.curse.id() - 1, false, false, true));
        player.sendSystemMessage(Component.translatable("curse.realized",
                Component.translatable(e.curse.titleKey())));
        // R196 effect_known：每条诅咒"学会"一次，播报其具体效果（per-curse，换诅咒会重新播报）
        if (markLearned(player.getUUID(), e.curse)) {
            player.sendSystemMessage(Component.translatable(e.curse.descKey()));
        }
        e.effectKnown = true;
        if (e.curse == ICPMCurse.CANNOT_WEAR_ARMOR) {
            dropAllArmor(player); // R196 onCurseRealized
        }
    }

    /** 每服务端 tick 检查 pending 到期并施加效果本体（R196 checkCurses realize 部分），
     *  并同步"女巫低吟"永久诅咒与 config/icpm.json 开关。 */
    public static void onServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            CurseEntry e = ENTRIES.get(player.getUUID());
            if (e != null && !e.realized) {
                if (((ServerLevel) player.level()).getGameTime() >= e.realizeAt) {
                    e.realized = true;
                    applyRealized(player, e);
                }
            }
            syncWhisper(player);
            announceActiveCurse(player);
        }
    }

    /** 当前【普通】诅咒类型（读 witch_curse 效果 amplifier；无则 null）。 */
    public static ICPMCurse getRegularCurse(Entity entity) {
        if (!(entity instanceof LivingEntity le)) {
            return null;
        }
        MobEffectInstance inst = le.getEffect(ICPM.WITCH_CURSE_HOLDER);
        return inst == null ? null : ICPMCurse.fromId(inst.getAmplifier() + 1);
    }

    /** 本次会话首次 tick 到玩家时，播报一次其身上现有的全部诅咒（普通 + 女巫低吟）。
     *  解决"重进存档后完全看不出自己中了什么诅咒"——效果图标只能显示"女巫诅咒"，
     *  具体是哪一条必须靠文字说明。 */
    private static void announceActiveCurse(ServerPlayer player) {
        if (!SESSION_CURSE_NOTIFIED.add(player.getUUID())) {
            return;
        }
        ICPMCurse regular = getRegularCurse(player);
        ICPMCurse whisper = getWhisperCurse(player);
        if (regular == null && whisper == null) {
            return;
        }
        if (regular != null) {
            player.sendSystemMessage(Component.translatable("curse.active.regular",
                    Component.translatable(regular.titleKey()),
                    Component.translatable(regular.descKey())));
        }
        if (whisper != null) {
            player.sendSystemMessage(Component.translatable("curse.active.whisper",
                    Component.translatable(whisper.titleKey()),
                    Component.translatable(whisper.descKey())));
        }
    }

    /** 女巫低吟：config 开启 → 施加独立的 witch_whisper 效果（amplifier 编码随机类型；无限时长）；
     *  效果随原版效果栈持久化，重进仍在；config 关闭 → 移除该效果。与普通诅咒槽完全独立。 */
    private static void syncWhisper(ServerPlayer player) {
        boolean enabled = name.icpm.common.ICPMConfig.isWitchWhisperEnabled();
        MobEffectInstance cur = player.getEffect(ICPM.WITCH_WHISPER_HOLDER);
        if (enabled) {
            if (cur == null) {
                // 施加一枚独立的女巫诅咒效果（低吟位），类型随机
                ICPMCurse curse = ICPMCurse.getRandom(player.getRandom());
                player.addEffect(new MobEffectInstance(ICPM.WITCH_WHISPER_HOLDER, -1,
                        curse.id() - 1, false, false, true));
                markLearned(player.getUUID(), curse);
                player.sendSystemMessage(Component.translatable("curse.realized",
                        Component.translatable(curse.titleKey())));
                player.sendSystemMessage(Component.translatable("message.icpm.whisper_curse",
                        Component.translatable(curse.titleKey())));
                if (curse == ICPMCurse.CANNOT_WEAR_ARMOR) {
                    dropAllArmor(player);
                }
            }
        } else {
            if (cur != null) {
                player.removeEffect(ICPM.WITCH_WHISPER_HOLDER);
            }
        }
    }

    /** 饮用去咒药水等解除【普通】诅咒（R196 removeCursesFromPlayer）。
     *  女巫低吟的永久诅咒不受影响——若仍在则追加提示。 */
    public static void lift(ServerPlayer player) {
        player.removeEffect(ICPM.WITCH_CURSE_HOLDER);
        ENTRIES.remove(player.getUUID());
        if (isWhispered(player)) {
            player.sendSystemMessage(Component.translatable("message.icpm.whisper_remains"));
        } else {
            player.sendSystemMessage(Component.translatable("curse.lifted"));
        }
    }

    /** 女巫死亡：移除其施加的全部诅咒（R196 removeCursesForWitch，含 pending 与已生效）。 */
    public static void removeForWitch(Entity witch) {
        if (witch == null || witch.level().isClientSide()) {
            return;
        }
        UUID witchUuid = witch.getUUID();
        Iterator<Map.Entry<UUID, CurseEntry>> it = ENTRIES.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, CurseEntry> en = it.next();
            CurseEntry e = en.getValue();
            if (e.witchUuid == null || !e.witchUuid.equals(witchUuid)) {
                continue;
            }
            it.remove();
            if (witch.level() instanceof ServerLevel sl) {
                Entity p = sl.getPlayerByUUID(en.getKey());
                if (p instanceof ServerPlayer sp) {
                    sp.removeEffect(ICPM.WITCH_CURSE_HOLDER); // active 也一并解除
                    sp.sendSystemMessage(Component.translatable("curse.lifted"));
                }
            }
        }
    }

    /** realize 为 cannot_wear_armor 时自动脱甲（R196 inventory.dropAllArmor）。 */
    private static void dropAllArmor(ServerPlayer player) {
        for (net.minecraft.world.entity.EquipmentSlot slot : net.minecraft.world.entity.EquipmentSlot.values()) {
            net.minecraft.world.entity.EquipmentSlot s = slot;
            if (s != net.minecraft.world.entity.EquipmentSlot.HEAD
                    && s != net.minecraft.world.entity.EquipmentSlot.CHEST
                    && s != net.minecraft.world.entity.EquipmentSlot.LEGS
                    && s != net.minecraft.world.entity.EquipmentSlot.FEET) {
                continue;
            }
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }
            player.setItemSlot(slot, ItemStack.EMPTY);
            player.drop(stack, false, false);
        }
    }

    // ==================== NBT 持久化（pending 与元数据；效果本体由原版效果栈持久化） ====================

    public static void save(Player player, ValueOutput tag) {
        if (player.level().isClientSide()) {
            return;
        }
        CurseEntry e = ENTRIES.get(player.getUUID());
        if (e != null) {
            tag.putInt(TAG_ID, e.curse.id());
            tag.putString(TAG_WITCH, e.witchUuid == null ? "" : e.witchUuid.toString());
            tag.putLong(TAG_REALIZE_AT, e.realizeAt);
            tag.putInt(TAG_REALIZED, e.realized ? 1 : 0);
            tag.putInt(TAG_KNOWN, e.effectKnown ? 1 : 0);
        }
        // 女巫低吟效果本体（witch_whisper）由原版效果栈随玩家 NBT 持久化，无需额外存档
    }

    public static void load(Player player, ValueInput tag) {
        if (player.level().isClientSide()) {
            return;
        }
        UUID uuid = player.getUUID();
        if (tag.getInt(TAG_ID).isPresent()) {
            CurseEntry e = new CurseEntry();
            e.curse = ICPMCurse.fromId(tag.getInt(TAG_ID).orElse(0));
            if (e.curse != null) {
                String w = tag.getString(TAG_WITCH).orElse("");
                e.witchUuid = w.isEmpty() ? null : UUID.fromString(w);
                e.realizeAt = tag.getLong(TAG_REALIZE_AT).orElse(-1L);
                e.realized = tag.getInt(TAG_REALIZED).orElse(0) != 0;
                e.effectKnown = tag.getInt(TAG_KNOWN).orElse(0) != 0;
                if (e.effectKnown) {
                    markLearned(uuid, e.curse);
                }
                ENTRIES.put(uuid, e);
            }
        }
    }
}
