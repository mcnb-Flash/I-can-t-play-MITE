package name.icpm.feature.curse;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityWitch;
import net.minecraft.entity.player.EntityPlayer;

/**
 * ICPM 女巫施加诅咒的 ASM 钩子体（1.12.2）。
 *
 * 对应 1.20.1 端 {@code WitchCurseForgeMixin}（注入 Witch.performRangedAttack）。
 *
 * <p><b>R196 语义</b>：女巫远程攻击（投掷药水）时，若玩家诅咒槽空闲，1/4 概率立即诅咒。
 */
public final class ICPMWitchHooks {

    private ICPMWitchHooks() {
    }

    /**
     * 钩子（HEAD，注入 EntityWitch.attackEntityWithRangedAttack(EntityLivingBase, float)）。
     */
    public static void onRangedAttack(EntityWitch witch, EntityLivingBase target, float power) {
        if (witch == null || !(target instanceof EntityPlayer)) {
            return;
        }
        EntityPlayer player = (EntityPlayer) target;
        if (!ICPMCurseManager.curseSlotFree(player)) {
            return;
        }
        if (witch.getRNG().nextInt(ICPMCurseManager.WITCH_CURSE_CHANCE) != 0) {
            return; // R196 1/4 概率
        }
        ICPMCurse curse = ICPMCurseManager.getRandomCurse(witch.getRNG());
        ICPMCurseManager.curse(player, witch, curse, ICPMCurseManager.CURSE_DELAY_TICKS);
    }
}
