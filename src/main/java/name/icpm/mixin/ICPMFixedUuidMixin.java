package name.icpm.mixin;

import name.icpm.feature.login.ICPMFixedUuidHooks;
import net.minecraft.server.network.NetHandlerLoginServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.UUID;

/**
 * R196 固定离线玩家 UUID（原 ASM CALL_REDIRECT，改 mixin @Redirect）。
 *
 * <p>重定向 {@code NetHandlerLoginServer.getOfflineProfile(GameProfile)} 内的静态调用
 * {@code UUID.nameUUIDFromBytes([B)} 为老 MITE 写死的固定 UUID（承接旧存档玩家数据）。
 *
 * <p>静态 INVOKE 的 redirect 方法本身为 static，参数仅为原调用参数（无接收者）。
 * NetHandlerLoginServer 同时存在于客户端/服务端 classpath，但该方法仅在服务端登录流程调用，无害。
 */
@Mixin(NetHandlerLoginServer.class)
public abstract class ICPMFixedUuidMixin {

    @Redirect(method = "getOfflineProfile(Lcom/mojang/authlib/GameProfile;)Lcom/mojang/authlib/GameProfile;",
            at = @At(value = "INVOKE", target = "Ljava/util/UUID;nameUUIDFromBytes([B)Ljava/util/UUID;"))
    private static UUID icpm$fixedUuid(byte[] name) {
        return ICPMFixedUuidHooks.onNameUUIDFromBytes(name);
    }
}
