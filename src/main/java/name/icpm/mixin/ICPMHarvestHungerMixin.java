package name.icpm.mixin;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * R196 挖掘方块<b>不</b>消耗饥饿。
 *
 * <p>判决源：R196 全量搜索 {@code addHungerServerSide / addHungerClientSide}，命中点只有
 * 移动、跳跃位移、攻击、放置方块、受伤、拉弓待机与 {@code FoodStats} 自身的每 tick 基础消耗；
 * {@code Block.harvestBlock} 里没有饥饿消耗。
 *
 * <p>1.12.2 原版在 {@code Block.harvestBlock} 开头写死 {@code player.addExhaustion(0.005F)}，
 * 这里抹掉。注意只作用于 {@code Block.harvestBlock} 本体，子类（如 {@code BlockIce}）自己加的
 * 消耗不在本次范围。
 */
@Mixin(Block.class)
public abstract class ICPMHarvestHungerMixin {

    @Redirect(method = "harvestBlock",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayer;addExhaustion(F)V"))
    private void icpm$noHarvestHunger(EntityPlayer player, float vanillaAmount) {
        // R196 无此消耗
    }
}
