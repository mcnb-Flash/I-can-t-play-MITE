package name.icpm.mixin;

import name.icpm.common.ICPMExperience;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/**
 * ICPM 经验机制（移植自 MITE R196）：覆盖 ServerPlayer.setExperiencePoints / setExperienceLevels。
 *
 * 背景：1.20.1 无 hurtServer；/xp set <数值>（points 模式）调 ServerPlayer.setExperiencePoints，
 * /xp set <数值>L（等级模式）调 setExperienceLevels。原版把值钳为非负，无法压到负等级。
 * 这里改走 ICPM 带符号体系：以"差量"方式交给 addExperience / addExperienceLevels
 * （内部 clamp 下限并 syncToVanilla 向客户端发包）。
 */
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerExperienceForgeMixin {

    @Overwrite
    public void setExperiencePoints(int amount) {
        Player player = (Player) (Object) this;
        // 以差量方式设置：delta = 目标 - 当前；addExperience 内部 clamp 下限 + 同步客户端，
        // 且 suppressHealing/suppressSound=true，避免"set"语义下误触升级回血/音效。
        ICPMExperience.INSTANCE.addExperience(player, amount - player.totalExperience, true, true);
    }

    @Overwrite
    public void setExperienceLevels(int levels) {
        Player player = (Player) (Object) this;
        int curLevel = ICPMExperience.INSTANCE.getExperienceLevel(player.totalExperience);
        // 差量 = 目标等级 - 当前等级；addExperienceLevels 内部已 suppressHealing/suppressSound。
        ICPMExperience.INSTANCE.addExperienceLevels(player, levels - curLevel);
    }
}
