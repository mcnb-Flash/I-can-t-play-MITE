package name.icpm.feature.squid;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.entity.passive.EntitySquid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.potion.PotionEffect;
import net.minecraft.world.World;

/**
 * ICPM 鱿鱼触碰麻痹（R196 EntitySquid.onCollideWithPlayer_ 忠实移植）的 ASM 钩子体。
 *
 * 对应 1.20.1 端 {@code SquidParalysisForgeMixin}（注入 Squid.aiStep TAIL，按 tickCount 节流模拟碰撞）。
 *
 * <p><b>R196 原文</b>：服务端、玩家距鱿鱼 &lt;1.0 格、不在船上 → 缓慢 III（200 tick）。
 *
 * <p><b>1.12.2 差异</b>：1.12.2 的 {@code EntitySquid} 没有 {@code onCollideWithPlayer}，
 * 故注入 {@code onLivingUpdate()}（protected，客户端/服务端都跑；服务端才施加效果）。
 */
public final class ICPMSquidHooks {

    /** R196：触碰判定距离（格） */
    private static final double TOUCH_RANGE_SQ = 1.0D * 1.0D;

    /** R196：效果时长 200 tick */
    private static final int SLOW_DURATION = 200;

    /** R196：缓慢 III（amplifier 2 = 0-based 的第三档） */
    private static final int SLOW_AMPLIFIER = 2;

    /** 节流：每 20 tick 检查一次 */
    private static final int CHECK_INTERVAL = 20;

    private ICPMSquidHooks() {
    }

    /**
     * 钩子（HEAD，注入 EntitySquid.onLivingUpdate()）。
     *
     * 钩子签名：{@code (EntitySquid 实例) -> void}
     */
    public static void onLivingUpdate(EntitySquid squid) {
        if (squid == null || squid.world == null || squid.world.isRemote) {
            return;
        }
        if (squid.ticksExisted % CHECK_INTERVAL != 0) {
            return; // 节流：每秒检查一次
        }
        World world = squid.world;
        for (EntityPlayer player : world.playerEntities) {
            if (!shouldParalyze(squid, player)) {
                continue;
            }
            player.addPotionEffect(new PotionEffect(MobEffects.SLOWNESS, SLOW_DURATION, SLOW_AMPLIFIER));
        }
    }

    /**
     * R196 判定：玩家在 1.0 格内、非创造/旁观、不在船上。
     * 抽成纯函数便于自检。
     */
    public static boolean shouldParalyze(Entity squid, EntityPlayer player) {
        if (squid == null || player == null) {
            return false;
        }
        if (player.isCreative() || player.isSpectator()) {
            return false;
        }
        // R196：坐在船上免疫（墨水触手碰不到船内玩家）
        if (player.getRidingEntity() instanceof EntityBoat) {
            return false;
        }
        return squid.getDistanceSq(player) < TOUCH_RANGE_SQ;
    }
}
