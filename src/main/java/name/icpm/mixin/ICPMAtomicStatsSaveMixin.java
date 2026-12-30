package name.icpm.mixin;

import net.minecraft.stats.ServerStatsCounter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * ServerStatsCounter（玩家统计 world/stats/&lt;uuid&gt;.json）存档原子化。
 *
 * 与 PlayerAdvancements 完全同源的问题（见 ICPMAtomicAdvancementSaveMixin 注释）：
 * vanilla save() 直接覆盖写主文件 → 崩溃/强杀留下 0 字节空文件 → 下次 load() parse 失败 →
 * 玩家统计（行走/击杀/挖掘等，即用户所称"其他数据"）被整份清零。
 *
 * <p><b>1.21.1 与 1.21.11 的实现差异</b>（javap 核实）：
 * <ul>
 *   <li>1.21.11：字段 {@code file} 为 {@code java.nio.file.Path}，save() 调
 *       {@code Files.newBufferedWriter(Path, Charset, OpenOption[])}；</li>
 *   <li>1.21.1：字段 {@code file} 为 {@code java.io.File}，save() 调
 *       {@code org.apache.commons.io.FileUtils.writeStringToFile(File, String)}。</li>
 * </ul>
 * 故本文件按 1.21.1 重写：@Shadow 用 File、@Redirect 改拦截 FileUtils.writeStringToFile，
 * 语义不变（写 .tmp → 原子 move 覆盖；构造器末尾清理历史 0 字节损坏文件）。
 */
@Mixin(ServerStatsCounter.class)
public abstract class ICPMAtomicStatsSaveMixin {

    private static final Logger LOGGER = LoggerFactory.getLogger("ICPM-StatsSave");

    @Shadow
    @Final
    private File file;

    /** save(): 把写入口从主文件改到同目录 .tmp，避免写一半崩溃留下 0 字节/截断的主文件。 */
    @Redirect(method = "save", at = @At(value = "INVOKE",
            target = "Lorg/apache/commons/io/FileUtils;writeStringToFile(Ljava/io/File;Ljava/lang/String;)V"))
    private static void icpm$writeToTmp(File file, String content) throws IOException {
        File tmp = file.toPath().resolveSibling(file.getName() + ".tmp").toFile();
        Files.writeString(tmp.toPath(), content, StandardCharsets.UTF_8);
    }

    /** save(): 正常写完后把 .tmp 原子替换主文件。 */
    @Inject(method = "save", at = @At("TAIL"))
    private void icpm$commitTmpToReal(CallbackInfo ci) {
        File tmp = this.file.toPath().resolveSibling(this.file.getName() + ".tmp").toFile();
        try {
            Files.move(tmp.toPath(), this.file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException atomicNotSupported) {
            try {
                Files.move(tmp.toPath(), this.file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                LOGGER.error("[ICPM] stats save commit (fallback) failed for {}", this.file, e);
            }
        } catch (IOException e) {
            LOGGER.error("[ICPM] stats save commit failed for {}", this.file, e);
        }
    }

    /** 构造器末尾：删除历史遗留 0 字节损坏统计文件（此时 file 字段已赋值）。 */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void icpm$purgeZeroByteCorruptFile(CallbackInfo ci) {
        try {
            if (this.file.isFile() && this.file.length() == 0L && this.file.delete()) {
                LOGGER.warn("[ICPM] purged 0-byte corrupt stats file: {}", this.file);
            }
        } catch (Exception ignored) {
            // 只读检查失败则跳过，交给 vanilla 原逻辑
        }
    }
}
