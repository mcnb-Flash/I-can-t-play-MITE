package name.icpm.mixin;

import name.icpm.common.ICPMCompostHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * ICPM 箱子堆肥（1.6.4 TileEntityChest.checkForWormComposting）。
 *
 * <p>1.20.1 箱子服务端没有 tick，故在玩家打开/关闭箱子时触发堆肥：箱子里每只活虫尝试吃一份可堆肥植物类物品，
 * 堆肥值累计满 1.0 时产出 1 个粪便。
 *
 * <p>API 适配（相对 1.21 Fabric）：1.20.1 的 {@code ChestBlockEntity} 用 NBT 而非 ValueInput/ValueOutput，
 * 且 {@code startOpen}/{@code stopOpen} 参数为 {@link Player}（1.21 为 ContainerUser）。
 * 堆肥进度由本 mixin 的 @Unique 字段持有，并在 {@code load}/{@code saveAdditional} 时持久化。
 */
@Mixin(ChestBlockEntity.class)
public abstract class ChestWormCompostForgeMixin {

    @Unique
    private float icpm$compost = 0.0f;

    @Inject(method = "startOpen", at = @At("HEAD"), require = 1)
    private void icpm$onStartOpen(Player player, CallbackInfo ci) {
        this.icpm$compost = ICPMCompostHelper.INSTANCE.tryCompostChest((ChestBlockEntity) (Object) this, this.icpm$compost);
    }

    @Inject(method = "stopOpen", at = @At("HEAD"), require = 1)
    private void icpm$onStopOpen(Player player, CallbackInfo ci) {
        this.icpm$compost = ICPMCompostHelper.INSTANCE.tryCompostChest((ChestBlockEntity) (Object) this, this.icpm$compost);
    }

    @Inject(method = "load", at = @At("TAIL"), require = 1)
    private void icpm$onLoad(CompoundTag tag, CallbackInfo ci) {
        this.icpm$compost = tag.getFloat("mite_compost");
    }

    @Inject(method = "saveAdditional", at = @At("TAIL"), require = 1)
    private void icpm$onSave(CompoundTag tag, CallbackInfo ci) {
        tag.putFloat("mite_compost", this.icpm$compost);
    }
}
