package name.icpm.mixin;

import name.icpm.item.ICPMReferencedBooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.WrittenBookItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * R196 ItemReferencedBook.java:22-27 onItemRightClick：
 * 服务端打开参考书时调用 addToReferencedBooksRead(held_item_stack)。
 * 1.21.11 对应 WrittenBookItem.use 的 RETURN 注入。
 */
@Mixin(WrittenBookItem.class)
public class ICPMWrittenBookUseMixin {

    @Inject(method = "use", at = @At("RETURN"))
    private void icpm$onReferencedBookRead(Level level, Player player, InteractionHand hand,
                                           CallbackInfoReturnable<InteractionResult> cir) {
        if (!(player instanceof ServerPlayer serverPlayer)) return;
        ItemStack stack = player.getItemInHand(hand);
        ICPMReferencedBooks.recordRead(serverPlayer, ICPMReferencedBooks.indexOf(stack));
    }
}
