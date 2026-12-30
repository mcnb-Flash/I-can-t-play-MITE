package name.icpm.feature.lang;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.Locale;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/**
 * ICPM 客户端本地化兜底注入（重载监听器版）。
 *
 * <p>背景：本模组以 coremod + {@code FMLCorePluginContainsFMLMod} 方式加载，导致 {@code assets/icpm}
 * 资源域不被 Forge 注册，Forge 的 mod 语言加载器读不到 {@code assets/icpm/lang/*.lang}，
 * 物品/方块名回退为注册键（如 {@code copper_coin.name}）。</p>
 *
 * <p>本类直接从<b>模组自身 jar 的类路径</b>（非资源包系统）读取
 * {@code /assets/icpm/lang/*.lang}，注入到 1.12.2 客户端 {@link I18n} 的静态 {@link Locale}
 * 内部翻译表（{@code properties} 字段），保证名称可翻译。</p>
 *
 * <p><b>为什么用重载监听器</b>：1.12.2 在启动期及每次资源重载（切换材质包 / 改语言 / 任何
 * {@code refreshResources}）都会重新加载 {@link Locale} 并清空其 {@code properties}，
 * 把一次性注入的翻译冲掉。因此本类在首次注入后，额外注册一个
 * {@link IResourceManagerReloadListener}，<b>每次资源重载后自动重新注入</b>，彻底压住回退。</p>
 *
 * <p><b>健壮性</b>：全程 try/catch 静默；幂等（重复 put 相同值无副作用）。</p>
 */
public final class ICPMClientLang {

    private static final Logger LOGGER = LogManager.getLogger("ICPM");
    private static boolean registered = false;

    private ICPMClientLang() {
    }

    /** 注入 icpm 自带语言文件 + 注册重载监听器（幂等，在 ICPM.init 客户端分支调用一次）。 */
    public static void inject() {
        injectLocales();
        registerReloadListener();
    }

    /** 只做注入，不碰监听器注册——重载回调必须走这条，否则会自己触发自己。 */
    private static void injectLocales() {
        injectLocale("en_us");
        injectLocale("zh_cn");
    }

    /**
     * 注册资源重载监听器：每次资源重载后重新注入，避免被 Locale 重载清空。
     *
     * <p><b>必须先置位再注册</b>：1.12.2 的 {@code SimpleReloadableResourceManager.registerReloadListener}
     * 会<b>立即同步回调</b>一次 {@code onResourceManagerReload}。如果先注册后置位，回调里若再次走到
     * 注册逻辑就会无限自我注册（实测启动期递归 1662 次、刷约 5000 行日志，靠 catch(Throwable)
     * 吞掉 StackOverflowError 才停下）。因此这里先置 {@code registered = true}，
     * 并把回调目标改成不含注册动作的 {@link #injectLocales()}。
     */
    private static void registerReloadListener() {
        if (registered) {
            return;
        }
        registered = true;   // 先置位，防重入（注册会同步回调一次）
        try {
            Minecraft mc = Minecraft.getMinecraft();
            IResourceManager rm = mc.getResourceManager();
            if (rm instanceof IReloadableResourceManager) {
                ((IReloadableResourceManager) rm).registerReloadListener(
                        (IResourceManagerReloadListener) resourceManager -> injectLocales());
                LOGGER.info("[ICPM] 已注册语言重载监听器（资源重载后自动重新注入 icpm 翻译）");
            } else {
                registered = false;
            }
        } catch (Throwable t) {
            registered = false;
            // 反射/类型转换失败 → 静默忽略，不中断启动
            LOGGER.warn("[ICPM] 注册语言重载监听器失败（已忽略）：{}", t.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private static void injectLocale(String localeName) {
        InputStream in = ICPMClientLang.class.getResourceAsStream("/assets/icpm/lang/" + localeName + ".lang");
        if (in == null) {
            return;
        }
        Map<String, String> entries = new HashMap<>();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) == '#') {
                    continue;
                }
                int eq = line.indexOf('=');
                if (eq <= 0) {
                    continue;
                }
                entries.put(line.substring(0, eq), line.substring(eq + 1));
            }
        } catch (IOException ignored) {
            return;
        }
        if (entries.isEmpty()) {
            return;
        }
        // ---- 键名归一化 ----
        // 本模组的 lang 文件沿用 MITE 1.6.4 时代的「无前缀」键（如 copper_mattock.name），
        // 而 1.12.2 的名称查找键是标准前缀形式：
        //   物品 item.<translationKey>.name / 方块 tile.<key>.name / 实体 entity.<key>.name
        // 直接把无前缀键注入 Locale 不会命中 → 物品名会回退为注册键。
        // 故对每个无前缀键额外注入三种标准别名；已有前缀的键原样保留（不重复处理）。
        Map<String, String> aliases = new HashMap<>();
        for (Map.Entry<String, String> e : entries.entrySet()) {
            String key = e.getKey();
            int dot = key.lastIndexOf(".name");
            if (dot <= 0) {
                continue;
            }
            String base = key.substring(0, dot);
            if (base.indexOf('.') >= 0) {
                continue;   // 已带前缀（item./tile./entity. 等）→ 不处理
            }
            aliases.put("item." + base + ".name", e.getValue());
            aliases.put("tile." + base + ".name", e.getValue());
            aliases.put("entity." + base + ".name", e.getValue());
        }
        entries.putAll(aliases);
        try {
            Field localeField = findStaticFieldOfType(I18n.class, Locale.class);
            if (localeField == null) {
                LOGGER.warn("[ICPM] 未找到 I18n.i18nLocale 字段，跳过语言注入");
                return;
            }
            Locale locale = (Locale) localeField.get(null);
            if (locale == null) {
                return;
            }
            // 注入到 Locale 的全部 Map<String,String> 翻译表（主表 + 兜底表），
            // 确保无论 formatMessage 先查哪张表都能命中。
            for (Field mapField : findMapFields(locale.getClass())) {
                Map<String, String> map = (Map<String, String>) mapField.get(locale);
                if (map != null) {
                    map.putAll(entries);
                }
            }
            LOGGER.info("[ICPM] 已注入 icpm 语言（{} 条 + {} 别名，{}）",
                    entries.size() - aliases.size(), aliases.size(), localeName);
        } catch (Throwable ignored) {
            // 反射失败（如字段名/结构随版本变化）→ 静默忽略，不影响游戏
        }
    }

    private static Field findStaticFieldOfType(Class<?> clazz, Class<?> type) {
        for (Field f : clazz.getDeclaredFields()) {
            if (f.getType() == type && Modifier.isStatic(f.getModifiers())) {
                f.setAccessible(true);
                return f;
            }
        }
        return null;
    }

    /** Locale 内部所有翻译表字段：类型为 {@code Map<String,String>}（非 Properties）的字段。 */
    private static List<Field> findMapFields(Class<?> clazz) {
        List<Field> result = new ArrayList<>();
        for (Field f : clazz.getDeclaredFields()) {
            Class<?> t = f.getType();
            if (Map.class.isAssignableFrom(t) && !Properties.class.isAssignableFrom(t)) {
                f.setAccessible(true);
                result.add(f);
            }
        }
        return result;
    }
}
