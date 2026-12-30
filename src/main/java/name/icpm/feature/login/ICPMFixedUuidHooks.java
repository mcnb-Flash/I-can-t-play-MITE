package name.icpm.feature.login;

import java.util.UUID;

/**
 * ICPM 固定离线玩家 UUID（R196 老 MITE 写死的固定 UUID，用于承接旧存档玩家数据）。
 *
 * 对应 1.20.1 端 {@code FixedPlayerUuidForgeMixin}（@Overwrite {@code UUIDUtil.createOfflinePlayerUUID}）。
 *
 * <p><b>1.12.2 注入点</b>：{@code NetHandlerLoginServer.getOfflineProfile(GameProfile)} 内的
 * {@code UUID.nameUUIDFromBytes([B)}（javap -c 实证该方法含 {@code OfflinePlayer:} 常量 +
 * nameUUIDFromBytes 调用）→ CALL_REDIRECT 替换为固定 UUID。
 */
public final class ICPMFixedUuidHooks {

    /** 老 MITE 写死的固定离线玩家 UUID（与 1.20.1 端同值） */
    public static final UUID MITE_UUID = UUID.fromString("00000000-0000-3004-998f-501a96e2ae48");

    private ICPMFixedUuidHooks() {
    }

    /**
     * 钩子（CALL_REDIRECT，注入 NetHandlerLoginServer.getOfflineProfile 内的
     * {@code java/util/UUID.nameUUIDFromBytes([B)Ljava/util/UUID;} 静态调用）。
     * <p>静态调用无接收者，故钩子签名就是原参数 → 原返回值。
     */
    public static UUID onNameUUIDFromBytes(byte[] name) {
        return MITE_UUID;
    }
}
