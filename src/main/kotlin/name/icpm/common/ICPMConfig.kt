package name.icpm.common

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import net.minecraftforge.fml.loading.FMLPaths
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/**
 * ICPM 全局配置（config/icpm.json；Forge 1.20.1）。
 *
 * 字段：witchWhisper / nightmareEra / poorTechnique(0~4) / weakStrike / noAttackCooldown。
 * 创造 / 作弊没有配置开关（由 JVM 参数 -Dicpm.devMode=true 控制，见 [ICPMDevMode]）。
 * 支持 // 与 块注释（写入带中文说明，读取自动剥离）。
 */
object ICPMConfig {

    private val LOGGER: Logger = LoggerFactory.getLogger("ICPM-Config")
    private val GSON: Gson = GsonBuilder().setPrettyPrinting().create()

    private const val LEGACY_KEY_ENABLE_CREATIVE = "enableCreativeMode"

    const val KEY_WITCH_WHISPER = "witchWhisper"
    const val KEY_NIGHTMARE = "nightmareEra"
    const val KEY_POOR_TECHNIQUE = "poorTechnique"
    const val KEY_WEAK_STRIKE = "weakStrike"
    const val KEY_NO_ATTACK_COOLDOWN = "noAttackCooldown"

    private const val COMMENT_MARK = "//"

    private fun file(): Path = FMLPaths.CONFIGDIR.get().resolve("icpm.json")

    private var witchWhisper = false
    private var nightmareEra = false
    private var poorTechnique = 0
    private var weakStrike = true
    private var noAttackCooldown = true

    /** 启动时加载（ICPM 构造调用）。 */
    fun init() {
        load()
    }

    /** 从 config/icpm.json 读取（自动剥离注释）；缺失 / 损坏时回退默认值并重建默认文件。 */
    @Synchronized
    fun load() {
        val path = file()
        var whisper = false
        var nightmare = false
        var technique = 0
        var weak = true
        var noCooldown = true
        if (Files.isRegularFile(path)) {
            var needsUpgrade = false
            try {
                val raw = Files.readString(path, StandardCharsets.UTF_8)
                needsUpgrade = !raw.contains(COMMENT_MARK) || raw.contains(LEGACY_KEY_ENABLE_CREATIVE)
                val obj = GSON.fromJson(stripComments(raw), JsonObject::class.java)
                if (obj != null) {
                    if (obj.has(KEY_WITCH_WHISPER)) whisper = obj.get(KEY_WITCH_WHISPER).asBoolean
                    if (obj.has(KEY_NIGHTMARE)) nightmare = obj.get(KEY_NIGHTMARE).asBoolean
                    if (obj.has(KEY_POOR_TECHNIQUE)) technique = obj.get(KEY_POOR_TECHNIQUE).asInt.coerceIn(0, 4)
                    if (obj.has(KEY_WEAK_STRIKE)) weak = obj.get(KEY_WEAK_STRIKE).asBoolean
                    if (obj.has(KEY_NO_ATTACK_COOLDOWN)) noCooldown = obj.get(KEY_NO_ATTACK_COOLDOWN).asBoolean
                }
            } catch (e: Exception) {
                LOGGER.warn("[ICPM] 读取 {} 失败，使用默认值", path, e)
            }
            witchWhisper = whisper
            nightmareEra = nightmare
            poorTechnique = technique
            weakStrike = weak
            noAttackCooldown = noCooldown
            if (needsUpgrade || !rawTextHasAllKeys(path)) {
                save()
            }
        } else {
            witchWhisper = false
            nightmareEra = false
            poorTechnique = 0
            weakStrike = true
            noAttackCooldown = true
            write(path)
        }
        LOGGER.info(
            "[ICPM] config {} whisper={} nightmare={} poorTechnique={} weakStrike={} noAttackCooldown={} devMode={}",
            path, witchWhisper, nightmareEra, poorTechnique, weakStrike, noAttackCooldown, ICPMDevMode.isEnabled()
        )
    }

    private fun rawTextHasAllKeys(path: Path): Boolean = try {
        val raw = Files.readString(path, StandardCharsets.UTF_8)
        raw.contains(KEY_WITCH_WHISPER) && raw.contains(KEY_NIGHTMARE) && raw.contains(KEY_POOR_TECHNIQUE) &&
            raw.contains(KEY_WEAK_STRIKE) && raw.contains(KEY_NO_ATTACK_COOLDOWN)
    } catch (e: Exception) {
        true
    }

    // ==================== getters ====================

    fun isWitchWhisperEnabled(): Boolean = witchWhisper
    fun isNightmareEnabled(): Boolean = nightmareEra
    fun poorTechniqueLevel(): Int = poorTechnique
    fun isWeakStrikeEnabled(): Boolean = weakStrike
    fun isNoAttackCooldownEnabled(): Boolean = noAttackCooldown

    // ==================== setters（命令回调，立即写盘） ====================

    @Synchronized
    fun setWitchWhisper(value: Boolean) { witchWhisper = value; save() }

    @Synchronized
    fun setNightmareEra(value: Boolean) { nightmareEra = value; save() }

    @Synchronized
    fun setPoorTechnique(value: Int) { poorTechnique = value.coerceIn(0, 4); save() }

    @Synchronized
    fun setWeakStrike(value: Boolean) { weakStrike = value; save() }

    @Synchronized
    fun setNoAttackCooldown(value: Boolean) { noAttackCooldown = value; save() }

    // ==================== 文件 IO ====================

    private fun save() {
        write(file())
    }

    private fun buildCommentedJson(): String {
        val sb = StringBuilder(1024)
        sb.append("// ===== ICPM 配置文件（config/icpm.json）=====\n")
        sb.append("// 支持 // 行注释；修改后重启游戏/服务器生效。\n")
        sb.append("// 取值说明：true = 开启，false = 关闭。\n")
        sb.append("// 注：创造 / 作弊没有配置开关（由 JVM 参数 -Dicpm.devMode=true 控制，默认关闭）。\n")
        sb.append("{\n")
        sb.append("  //女巫低吟：true = 玩家永久携带一枚随机女巫诅咒（去咒药水无法解除或变更），且女巫仍可叠加普通诅咒；false = 关闭（默认）。\n")
        sb.append("  \"").append(KEY_WITCH_WHISPER).append("\": ").append(witchWhisper).append(",\n\n")
        sb.append("  //噩梦时代：true = 世界始终为夜晚，且每个游戏日 80% 为血月；false = 关闭（默认）。\n")
        sb.append("  \"").append(KEY_NIGHTMARE).append("\": ").append(nightmareEra).append(",\n\n")
        sb.append("  //技术不佳档位：0 = 关闭（默认）；1~4 档，每档 耐久消耗 +25%、攻击力 -25%、挖掘速度 -25%。\n")
        sb.append("  \"").append(KEY_POOR_TECHNIQUE).append("\": ").append(poorTechnique).append(",\n\n")
        sb.append("  //弱击（R196 原版机制）：true = 启用（默认）。未持工具时，只要「生命小于 2 或 饱食+营养等于 0 或 攻击属性小于 1」之一成立，近战只击退、不造成伤害。\n")
        sb.append("  //                       false = 关闭弱击，空手/未持工具也能正常对生物造成伤害。\n")
        sb.append("  \"").append(KEY_WEAK_STRIKE).append("\": ").append(weakStrike).append(",\n\n")
        sb.append("  //无攻击速度（1.6.4 原版机制）：true = 启用（默认）。近战无视武器攻击冷却，每次挥击都按满伤害结算；false = 保留现代版攻击冷却。\n")
        sb.append("  \"").append(KEY_NO_ATTACK_COOLDOWN).append("\": ").append(noAttackCooldown).append("\n")
        sb.append("}\n")
        return sb.toString()
    }

    private fun write(path: Path) {
        try {
            Files.createDirectories(path.parent)
            Files.writeString(path, buildCommentedJson(), StandardCharsets.UTF_8)
        } catch (e: IOException) {
            LOGGER.error("[ICPM] 写入 {} 失败", path, e)
        }
    }

    /** 剥离行注释与块注释（字符串字面量内不受影响）。 */
    private fun stripComments(text: String): String {
        val out = StringBuilder(text.length)
        var inString = false
        var escape = false
        var i = 0
        val n = text.length
        while (i < n) {
            val c = text[i]
            if (inString) {
                out.append(c)
                if (escape) escape = false else if (c == '\\') escape = true else if (c == '"') inString = false
                i++
                continue
            }
            if (c == '"') { inString = true; out.append(c); i++; continue }
            if (c == '/' && i + 1 < n && text[i + 1] == '/') {
                i += 2
                while (i < n && text[i] != '\n') i++
                continue
            }
            if (c == '/' && i + 1 < n && text[i + 1] == '*') {
                i += 2
                while (i + 1 < n && !(text[i] == '*' && text[i + 1] == '/')) i++
                i = minOf(i + 2, n)
                continue
            }
            out.append(c)
            i++
        }
        return out.toString()
    }
}
