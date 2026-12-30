package name.icpm.mixin;

import name.icpm.item.ICPMReferencedBooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

/**
 * R196 jv.java:88,201-206,253-258 —— 参考书阅读记录持久化。
 *
 * 1.21.11 玩家存档已从 CompoundTag 改为 ValueInput/ValueOutput，
 * 仍以 int[] 键 "referenced_books_read" 保存 1..9 的已读索引，与 R196 存档口径一致；
 * 运行时集合按玩家 UUID 存放于 ICPMReferencedBooks。
 */
@Mixin(ServerPlayer.class)
public class ICPMReferencedBookReadMixin {

    private static final String TAG_BOOKS = "referenced_books_read";

    @Inject(method = "addAdditionalSaveData", at = @At("HEAD"))
    private void icpm$saveReferencedBooks(ValueOutput output, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        int[] read = ICPMReferencedBooks.getReadIndices(self.getUUID()).stream().mapToInt(Integer::intValue).toArray();
        if (read.length > 0) {
            output.putIntArray(TAG_BOOKS, read);
        }
    }

    @Inject(method = "readAdditionalSaveData", at = @At("HEAD"))
    private void icpm$loadReferencedBooks(ValueInput input, CallbackInfo ci) {
        ServerPlayer self = (ServerPlayer) (Object) this;
        Optional<int[]> arr = input.getIntArray(TAG_BOOKS);
        if (arr.isEmpty()) return;
        int[] values = arr.get();
        ICPMReferencedBooks.setReadIndices(self.getUUID(),
                java.util.Arrays.stream(values).boxed().toList());
    }
}
