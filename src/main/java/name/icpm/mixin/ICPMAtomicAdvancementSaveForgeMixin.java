package name.icpm.mixin;

import net.minecraft.server.PlayerAdvancements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * PlayerAdvancements 存档原子化（根治「每次重进成就丢失」）。
 *
 * <p>1.20.1 适配：类位于 {@code net.minecraft.server.PlayerAdvancements}，字段
 * {@code playerSavePath} 为 {@link Path}；vanilla save() 经 {@code Files.newBufferedWriter}
 * 直接覆盖写主文件 → 崩溃截断为 0 字节 → 下次 load() 解析失败 → 成就整份清零。
 *
 * <p>修复：save() 的 newBufferedWriter 重定向到 .tmp；save() 末尾原子 move 覆盖主文件；
 * load() 前清理历史遗留 0 字节损坏文件。与 Fabric 机制一致。
 */
@Mixin(PlayerAdvancements.class)
public abstract class ICPMAtomicAdvancementSaveForgeMixin {

    private static final Logger LOGGER = LoggerFactory.getLogger("ICPM-AdvancementSave");

    @Shadow
    @Final
    private Path playerSavePath;

    /** save(): 把目标文件从主路径改到同目录 .tmp，避免打开即截断主文件。 */
    @Redirect(method = "save", at = @At(value = "INVOKE",
            target = "Ljava/nio/file/Files;newBufferedWriter(Ljava/nio/file/Path;Ljava/nio/charset/Charset;[Ljava/nio/file/OpenOption;)Ljava/io/BufferedWriter;"),
            require = 1)
    private static BufferedWriter icpm$writeToTmp(Path path, Charset charset, OpenOption[] options) throws IOException {
        Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
        return Files.newBufferedWriter(tmp, charset, options);
    }

    /** save(): 正常写完 .tmp 后，原子替换主文件（优先 ATOMIC_MOVE，不支持则普通 REPLACE）。 */
    @Inject(method = "save", at = @At("TAIL"))
    private void icpm$commitTmpToReal(CallbackInfo ci) {
        Path tmp = this.playerSavePath.resolveSibling(this.playerSavePath.getFileName().toString() + ".tmp");
        try {
            Files.move(tmp, this.playerSavePath,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException atomicNotSupported) {
            try {
                Files.move(tmp, this.playerSavePath, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                LOGGER.error("[ICPM] advancement save commit (fallback) failed for {}", this.playerSavePath, e);
            }
        } catch (IOException e) {
            LOGGER.error("[ICPM] advancement save commit failed for {}", this.playerSavePath, e);
        }
    }

    /** load(): 删除历史遗留的 0 字节损坏档案（崩溃截断产物），消除 parse 报错与成就整份清零。 */
    @Inject(method = "load", at = @At("HEAD"))
    private void icpm$purgeZeroByteCorruptFile(CallbackInfo ci) {
        try {
            if (Files.isRegularFile(this.playerSavePath) && Files.size(this.playerSavePath) == 0L) {
                Files.delete(this.playerSavePath);
                LOGGER.warn("[ICPM] purged 0-byte corrupt advancement file: {}", this.playerSavePath);
            }
        } catch (IOException e) {
            // 只读检查失败则跳过，交给 vanilla 原逻辑
        }
    }
}
