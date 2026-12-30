package name.icpm.mixin;

import name.icpm.common.ICPMExperience;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 经验入口接管（R196 EntityPlayer.addExperience，Forge 1.20.1）。
 *
 * 1.20.1 真实经验来源（击杀掉落经验球 ExperienceOrb、挖矿/烧炼、生物经验）
 * 全部走 {@code Player.giveExperiencePoints(int)}，它直接改 totalExperience 并调用
 * giveExperienceLevels，完全不经过 ServerPlayer.setExperiencePoints / setExperienceLevels
 * （那两个只被 /xp set 命令调用）。已有的 {@link ServerPlayerExperienceForgeMixin}
 * 因此管不到游戏内经验，导致 ICPM 自定义经验曲线、血量/饱食上限、升级音效全部不生效。
 *
 * 此处在 giveExperiencePoints 头部接管，保留 Forge 的 PlayerXpEvent.XpChange 事件语义，
 * 再把实际增量交给 ICPMExperience.addExperience（内部走 ICPM 等级曲线、钳制下限、
 * 同步 PlayerStatsManager 血量/饱食上限并发送 ClientboundSetExperiencePacket）。
 */
@Mixin(Player.class)
public abstract class PlayerExperienceForgeMixin {

    @Inject(method = "giveExperiencePoints", at = @At("HEAD"), cancellable = true)
    private void icpm$r196GiveExperiencePoints(int amount, CallbackInfo ci) {
        Player player = (Player) (Object) this;
        PlayerXpEvent.XpChange event = new PlayerXpEvent.XpChange(player, amount);
        if (MinecraftForge.EVENT_BUS.post(event)) {
            ci.cancel();
            return;
        }
        int finalAmount = event.getAmount();
        // R196 EntityPlayer.addExperience: addScore(amount) 仅正数累计经验分数
        if (finalAmount > 0 && !player.level().isClientSide) {
            player.increaseScore(finalAmount);
        }
        ICPMExperience.INSTANCE.addExperience(player, finalAmount);
        ci.cancel();
    }
}
