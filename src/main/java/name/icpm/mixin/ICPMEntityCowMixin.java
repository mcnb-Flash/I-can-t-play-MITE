package name.icpm.mixin;

import net.minecraft.entity.passive.EntityCow;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.init.SoundEvents;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumHand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import name.icpm.feature.livestock.ICPMLivestockProduce;

/**
 * 挤奶：MITE 的牛不是"随时能挤"，要攒够一桶的量（100）才行。
 *
 * <p>判决源 {@code ItemVessel.java:117-130}：{@code cow.getMilk() >= standard_volume * 25}，
 * 桶的 {@code standard_volume} 是 4（{@code ItemBucket.java:36}），也就是 100；挤一次扣 100。
 * 牛出生时的初始值就是 100（{@code EntityCow.java:42 setMilk(100)}）。
 *
 * <p>这里在 HEAD 直接接管挤奶分支，而不是在 RETURN 里补扣奶 —— 因为原版
 * {@code processInteract} 的另一条出口是 {@code super.processInteract}（喂小麦等），
 * 拿返回值根本分不清是挤奶成功还是喂食成功。接管体逐句照抄原版字节码，只多一行扣奶。
 *
 * <p>注意原版挤奶分支本身就带"创造模式不可挤"的判断，这里一并保留。
 * 客户端也要拿到正确的奶量，否则会出现"客户端返回 false 导致压根没发包"。
 */
@Mixin(EntityCow.class)
public abstract class ICPMEntityCowMixin {

    @Inject(method = "processInteract", at = @At("HEAD"), cancellable = true)
    private void icpm$milk(EntityPlayer player, EnumHand hand, CallbackInfoReturnable<Boolean> cir) {
        EntityCow self = (EntityCow) (Object) this;
        ItemStack held = player.getHeldItem(hand);
        if (held.getItem() != Items.BUCKET || player.capabilities.isCreativeMode || self.isChild()) {
            return;
        }
        if (ICPMLivestockProduce.getMilk(self) < ICPMLivestockProduce.MILK_PER_BUCKET) {
            cir.setReturnValue(false);
            return;
        }
        player.playSound(SoundEvents.ENTITY_COW_MILK, 1.0F, 1.0F);
        held.shrink(1);
        if (held.isEmpty()) {
            player.setHeldItem(hand, new ItemStack(Items.MILK_BUCKET));
        } else if (!player.inventory.addItemStackToInventory(new ItemStack(Items.MILK_BUCKET))) {
            player.dropItem(new ItemStack(Items.MILK_BUCKET), false);
        }
        ICPMLivestockProduce.setMilk(self,
                ICPMLivestockProduce.getMilk(self) - ICPMLivestockProduce.MILK_PER_BUCKET);
        cir.setReturnValue(true);
    }
}
