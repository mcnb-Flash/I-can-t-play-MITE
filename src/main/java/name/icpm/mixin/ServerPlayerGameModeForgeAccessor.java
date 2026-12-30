package name.icpm.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 暴露 ServerPlayerGameMode.player / level（供收获附魔 mixin 使用，1.20.1） */
@Mixin(ServerPlayerGameMode.class)
public interface ServerPlayerGameModeForgeAccessor {

    @Accessor("player")
    ServerPlayer icpm$getPlayer();

    @Accessor("level")
    ServerLevel icpm$getLevel();
}
