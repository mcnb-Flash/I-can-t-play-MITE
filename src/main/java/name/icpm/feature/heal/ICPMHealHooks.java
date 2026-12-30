package name.icpm.feature.heal;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.MobEffects;
import net.minecraft.world.EnumDifficulty;

/**
 * R196 回血规则（判决源 EntityPlayer.java:714：仅和平难度自动回血；
 * 非和平难度的食物饱食度自然回血在 R196 已被移除）。
 *
 * 忠实移植：取消玩家在非和平难度的自然回血，但放行以下三种情况：
 *  ① ICPM 自身授权的回血（再生附魔 / 饱和回血等，经 {@link ICPMHealGuard#healAuthorized}）；
 *  ② 生命恢复（Regeneration）药水效果（R196 保留魔法回血，本实现不对其限速）；
 *  ③ 和平难度（R196 保留的原版和平回血）。
 *
 * 注：瞬时治疗药水（instant health）走同一 heal() 入口，当前一并被拦（与 Fabric ICPM 端一致）。
 * 若 R196 实测允许玩家喝治疗药水回血，应以包装方式改用 ICPMHealGuard.healAuthorized 放行——已记录在案。
 */
public final class ICPMHealHooks {

    private ICPMHealHooks() {
    }

    /**
     * HEAD_CANCEL_IF 钩子：返回 true 取消原版 heal()（即拦截自然回血）。
     * 仅对玩家生效；其它实体（mob）的回血不受影响。
     */
    public static boolean onHeal(EntityLivingBase self, float amount) {
        if (!(self instanceof EntityPlayer)) {
            return false; // 不拦 mob 的回血
        }
        EntityPlayer player = (EntityPlayer) self;

        // ① ICPM 授权回血
        if (ICPMHealGuard.isAuthorized()) {
            return false;
        }
        // ② 生命恢复药水：放行
        if (player.isPotionActive(MobEffects.REGENERATION)) {
            return false;
        }
        // ③ 和平难度：放行（R196 保留的和平回血）
        if (player.world != null && player.world.getDifficulty() == EnumDifficulty.PEACEFUL) {
            return false;
        }
        // 其余（非和平难度的食物自然回血）→ 取消
        return true;
    }
}
