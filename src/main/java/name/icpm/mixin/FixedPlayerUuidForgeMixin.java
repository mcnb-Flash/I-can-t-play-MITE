package name.icpm.mixin;

import net.minecraft.core.UUIDUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

import java.util.UUID;

/**
 * 让新 jar 用老 MITE 写死的自定义 UUID（00000000-0000-3004-998f-501a96e2ae48）替代标准离线 UUID
 * （OfflinePlayer:mcnb），从而直接读取旧存档里的 playerdata/00000000-...dat 与 level.dat 的
 * Data.Player，而不新建空白玩家、与旧数据互相覆盖（Forge 1.20.1 适配）。
 *
 * 改这个派生源（UUIDUtil.createOfflinePlayerUUID），服务端实体 UUID / 客户端 GameProfile /
 * 本地玩家 UUID / playerdata 文件名 全部自动一致，一处搞定。
 *
 * 副作用：本 mod 面向单人游戏；专用多人（含 LAN 开放）下所有离线玩家会共用此 UUID，勿用于多人服务器。
 */
@Mixin(UUIDUtil.class)
public abstract class FixedPlayerUuidForgeMixin {

    private static final UUID MITE_UUID = UUID.fromString("00000000-0000-3004-998f-501a96e2ae48");

    /**
     * @author ICPM
     * @reason 使用老 MITE 写死的固定玩家 UUID，以承接旧存档玩家数据。
     */
    @Overwrite
    public static UUID createOfflinePlayerUUID(String string) {
        return MITE_UUID;
    }
}
