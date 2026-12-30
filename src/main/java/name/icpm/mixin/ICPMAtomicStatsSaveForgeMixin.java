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
 * <p>1.20.1 适配：字段 {@code file} 为 {@link java.io.File}（非 Path）；vanilla save() 经
 * {@code org.apache.commons.io.FileUtils.writeStringToFile(File, String)} 直接覆盖写主文件 →
 * 崩溃截断为 0 字节 → 下次构造/parse 失败 → 玩家统计被整份清零。
 *
 * <p>修复：把 writeStringToFile 重定向到 .tmp（JDK Files.write，避免引入 commons-io 编译依赖），
 * 写完原子 move 覆盖主文件；构造器 &lt;init&gt; TAIL 清理历史 0 字节损坏文件。
 */
@Mixin(ServerStatsCounter.class)
public abstract class ICPMAtomicStatsSaveForgeMixin {

    private static final Logger LOGGER = LoggerFactory.getLogger("ICPM-StatsSave");

    @Shadow
    @Final
    private File file;

    /** save(): 把写入重定向到 .tmp，避免打开即截断主文件，随后原子 move 覆盖。 */
    @Redirect(method = "save", at = @At(value = "INVOKE",
            target = "Lorg/apache/commons/io/FileUtils;writeStringToFile(Ljava/io/File;Ljava/lang/String;)V"),
            require = 1)
    private static void icpm$writeToTmp(File file, String data) throws IOException {
        File tmp = new File(file.getPath() + ".tmp");
        Files.write(tmp.toPath(), data.getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(tmp.toPath(), file.toPath(),
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException atomicNotSupported) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** 构造器（读档路径）末尾：删除历史遗留 0 字节损坏统计文件（此时 file 字段已赋值）。 */
    @Inject(method = "<init>", at = @At("TAIL"))
    private void icpm$purgeZeroByteCorruptFile(CallbackInfo ci) {
        try {
            if (Files.isRegularFile(this.file.toPath()) && Files.size(this.file.toPath()) == 0L) {
                Files.delete(this.file.toPath());
                LOGGER.warn("[ICPM] purged 0-byte corrupt stats file: {}", this.file);
            }
        } catch (IOException e) {
            // 只读检查失败则跳过
        }
    }
}
