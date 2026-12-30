package name.icpm.feature.moon;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * ICPM 血月：夜晚无法入睡（R196 百科：整夜不能睡觉）的 ASM 钩子体。
 *
 * 对应 1.20.1 端 {@code ICPMMoonNoSleepForgeMixin}（注入 ServerPlayer.startSleepInBed）。
 * 1.12.2 的对应方法名是 {@code EntityPlayer.trySleep(BlockPos)}（1.13+ 才改名 sleepInBed），
 * 返回 {@code EntityPlayer.SleepResult}。
 *
 * <p>钩子语义（HEAD_CANCEL_WITH_VALUE）：返回 null = 放行（正常入睡）；
 * 返回 {@link EntityPlayer.SleepResult#OTHER_PROBLEM} = 取消入睡并以该结果返回。
 * （不返回 null，避免调用方对返回值做 switch 时 NPE。）
 */
public final class ICPMMoonHooks {

    private ICPMMoonHooks() {
    }

    /**
     * 钩子：{@code (EntityPlayerMP 实例, BlockPos) -> EntityPlayer.SleepResult}
     */
    public static EntityPlayer.SleepResult onTrySleep(EntityPlayerMP player, BlockPos pos) {
        if (player == null || player.world == null) {
            return null;
        }
        if (!ICPMMoonPhase.isBloodMoonNight(player.world)) {
            return null;
        }
        // R196：血月整夜不能睡觉
        player.sendStatusMessage(new TextComponentTranslation("message.icpm.blood_moon_no_sleep"), true);
        return EntityPlayer.SleepResult.OTHER_PROBLEM;
    }
}
