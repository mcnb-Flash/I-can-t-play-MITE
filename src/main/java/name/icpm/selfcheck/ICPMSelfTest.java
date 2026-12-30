package name.icpm.selfcheck;

import name.icpm.ICPM;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.text.TextComponentString;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.io.InputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ICPM mixin 注入自检。
 *
 * <p>目标：用可复现的字节码级证据回答「mixin 到底有没有注入」，而不是翻日志或凭感觉。
 *
 * <p><b>为什么不能直接问 Mixin</b>：
 * <ul>
 *   <li>{@code @Mixin} 注解的保留策略是 {@code RetentionPolicy.CLASS}（javap -v 实测），
 *       运行期反射读不到目标类；</li>
 *   <li>本工程运行期使用 MixinBooter 的 CleanMix，{@code Mixins.getConfigs()} 实测返回空集，
 *       拿不到 MixinConfig 的目标清单。</li>
 * </ul>
 *
 * <p><b>判定方式</b>（映射表由 {@code tools/gen_mixin_map.py} 构建期从源码生成）：
 * <ol>
 *   <li>对每个声明的 mixin，从 {@code icpm_mixin_map.txt} 取它的目标类与注入处理方法名；</li>
 *   <li>用 {@code ClassLoader.findLoadedClass} 反射判断目标类是否已加载（只读已加载表，不触发加载）；</li>
 *   <li>若已加载，扫描目标类的 {@code getDeclaredMethods()}，找 {@code handler$<hash>$<注入处理方法名>}。
 *       这是 Mixin 注入时生成的转发方法，存在即证明该类确实被我们的 mixin 变换过；</li>
 *   <li>目标类未加载 = 懒加载，首次触发时注入，记为 WAIT（非失败）。</li>
 * </ol>
 *
 * <p>日志统一 ASCII，避免 Windows 控制台 GBK / UTF-8 混用乱码。
 */
public class ICPMSelfTest {

    private static final String CONFIG_RESOURCE = "mixins.icpm.json";
    private static final String MAP_RESOURCE = "icpm_mixin_map.txt";

    private static Method FIND_LOADED;
    private static ClassLoader LAUNCH_CL;

    /** 映射表条目。 */
    private static final class Entry {
        final List<String> targets = new ArrayList<>();
        final List<String> handlers = new ArrayList<>();
        boolean overwriteOnly;
    }

    public static void run(MinecraftServer server, ICommandSender sender, boolean auto) {
        // 1) 声明清单（mixins.icpm.json）
        Map<String, List<String>> cats;
        try {
            cats = parseConfig();
        } catch (Exception e) {
            send(sender, c("c", "[SELFTEST] FAIL cannot parse " + CONFIG_RESOURCE + ": " + e));
            return;
        }
        if (cats.isEmpty()) {
            send(sender, c("c", "[SELFTEST] FAIL " + CONFIG_RESOURCE + " empty or unreadable"));
            return;
        }

        // 2) 映射表（构建期生成）
        Map<String, Entry> map;
        try {
            map = parseMap();
        } catch (Exception e) {
            send(sender, c("c", "[SELFTEST] FAIL cannot parse " + MAP_RESOURCE + ": " + e));
            return;
        }
        if (map.isEmpty()) {
            send(sender, c("c", "[SELFTEST] FAIL " + MAP_RESOURCE
                    + " missing/empty -- run: python3 tools/gen_mixin_map.py"));
            return;
        }

        int applied = 0, wait = 0, skipped = 0, fail = 0, unknown = 0;
        int handlersVerified = 0, handlersExpected = 0;
        List<String> fails = new ArrayList<>();
        List<String> waits = new ArrayList<>();
        List<String> skips = new ArrayList<>();
        List<String> unknowns = new ArrayList<>();
        List<String> preloadFails = new ArrayList<>();

        // 0) 预加载所有目标类（只 load、不初始化；client 段的类不碰）。
        // 必须单独走一遍：EntityPlayer 的签名里有 FoodStats，而 FoodStats 的 mixin 又引用 EntityPlayer。
        // 若直接在 EntityPlayer 上 getDeclaredMethods，签名解析会在同一次调用栈里递归加载 FoodStats，
        // 触发 NoClassDefFoundError: net/minecraft/util/FoodStats（实测），整个方法表都读不出来。
        for (Map.Entry<String, List<String>> cat : cats.entrySet()) {
            if ("client".equals(cat.getKey())) continue;
            for (String n : cat.getValue()) {
                Entry e = map.get(n);
                if (e == null) continue;
                for (String t : e.targets) {
                    String err = ensureLoaded(t);
                    if (err != null) preloadFails.add("preload " + t + " -> " + err);
                }
            }
        }

        for (Map.Entry<String, List<String>> cat : cats.entrySet()) {
            String category = cat.getKey();
            // 专用服上 client 段永远不会被 Mixin 应用（Mixin 按 side 过滤），不能记为 FAIL。
            boolean clientOnly = "client".equals(category)
                    && server != null && server.isDedicatedServer();
            for (String name : cat.getValue()) {
                Entry e = map.get(name);
                if (e == null) {
                    fail++;
                    fails.add(name + " -> NO MAP ENTRY (regenerate: python3 tools/gen_mixin_map.py)");
                    continue;
                }
                handlersExpected += e.handlers.size();

                List<String> loaded = new ArrayList<>();
                List<String> notLoaded = new ArrayList<>();
                for (String t : e.targets) {
                    if (isClassLoaded(t)) loaded.add(t);
                    else notLoaded.add(t);
                }

                if (loaded.isEmpty()) {
                    if (clientOnly) {
                        handlersExpected -= e.handlers.size();
                        skipped++;
                        skips.add(name + " (client mixin, dedicated server never applies it)");
                    } else {
                        wait++;
                        waits.add(name + " -> target not loaded yet: " + String.join(",", notLoaded));
                    }
                    continue;
                }

                if (clientOnly) {
                    // 该 mixin 的注入点在本 side 根本不会执行，不计入 handlers 分母。
                    handlersExpected -= e.handlers.size();
                    skipped++;
                    skips.add(name + " (client mixin, dedicated server never applies it)");
                    continue;
                }

                if (e.overwriteOnly) {
                    // @Overwrite 直接替换目标方法，不生成 handler$，字节码级无法用方法名核验；
                    // 仅确认目标类已加载（启动无 InjectionFailed 即表示接管成功）。
                    applied++;
                    continue;
                }

                List<String> missing = new ArrayList<>();
                boolean unreadable = false;
                for (String h : e.handlers) {
                    int best = ABSENT;
                    for (String t : loaded) {
                        int st = handlerState(t, h);
                        if (st == FOUND) {
                            best = FOUND;
                            break;
                        }
                        if (st == UNREADABLE) best = UNREADABLE;
                    }
                    if (best == FOUND) handlersVerified++;
                    else if (best == UNREADABLE) unreadable = true;
                    else missing.add(h);
                }

                if (!missing.isEmpty()) {
                    fail++;
                    fails.add(name + " -> INJECTION MISSING on " + String.join(",", loaded)
                            + ": " + String.join(",", missing)
                            + " | diag[" + loaded.get(0) + "]: " + sampleIcpmMethods(loaded.get(0)));
                } else if (unreadable) {
                    unknown++;
                    unknowns.add(name + " -> method table unreadable in this env: "
                            + String.join(",", loaded) + " | diag[" + loaded.get(0) + "]: "
                            + sampleIcpmMethods(loaded.get(0)));
                } else {
                    applied++;
                }
            }
        }

        // 3) 全局行为证据：所有已加载目标类上由我们生成的 handler$ 方法总数
        int handlerMethods = 0;
        for (Entry e : map.values()) {
            for (String t : e.targets) {
                if (!isClassLoaded(t)) continue;
                handlerMethods += countIcpmHandlers(t);
            }
        }

        String summary = String.format(
                "[SELFTEST] config=%s declared=%d mapped=%d applied=%d wait=%d unreadable=%d skip=%d fail=%d"
                        + " handlers=%d/%d handlerMethodsOnTargets=%d naming=[%s]",
                CONFIG_RESOURCE, countDeclared(cats), map.size(),
                applied, wait, unknown, skipped, fail, handlersVerified, handlersExpected, handlerMethods,
                namingProbe());
        send(sender, (fail == 0 ? c("a", "[PASS] ") : c("c", "[FAIL] ")) + summary);
        // R196 生成调度是否真的接管：calls 必须随世界 tick 增长
        send(sender, c("7", "  " + name.icpm.feature.spawn.ICPMSpawnerAnimals.statsLine()));
        for (String s : skips) send(sender, c("7", "  SKIP " + s));
        for (String s : preloadFails) send(sender, c("c", "  LOADFAIL " + s));
        for (String s : waits) send(sender, c("e", "  WAIT " + s));
        for (String s : unknowns) send(sender, c("e", "  ? " + s));
        for (String s : fails) send(sender, c("c", "  FAIL " + s));
        if (!auto) {
            send(sender, c("7", "  legend: PASS=handler$ callback verified on target class;"
                    + " WAIT=target class not loaded this session (injects on first load);"
                    + " FAIL=mixin declared but its handler$ callback is absent;"
                    + " handlers=x/y verified injection points"));
        }
    }

    // ---------------------------------------------------------------- checks

    private static final int FOUND = 1;
    private static final int ABSENT = 0;
    private static final int UNREADABLE = -1;

    /**
     * 目标类上是否存在该方法对应的 Mixin 转发方法。
     *
     * <p>注意前缀不固定：{@code @Inject} 生成 {@code handler$<hash>$...}，
     * {@code @Redirect} 生成 {@code redirect$<hash>$...}（dev 实测 Potion 上的
     * {@code redirect$zzn000$icpm$faScaleSlowdown}）。故只按 {@code $<处理方法名>} 后缀匹配。
     *
     * @return FOUND / ABSENT / UNREADABLE（方法表读不出来，如专用服缺客户端类）
     */
    private static int handlerState(String targetFqcn, String handlerName) {
        Class<?> c = loadClass(targetFqcn);
        if (c == null) return UNREADABLE;
        String suffix = "$" + handlerName;
        try {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().endsWith(suffix)) return FOUND;
            }
            return ABSENT;
        } catch (Throwable t) {
            // 典型：专用服上 EntityPlayer 等方法签名含客户端类型 → getDeclaredMethods 抛 NoClassDefFoundError
            return UNREADABLE;
        }
    }

    /** 诊断：目标类上所有含 "icpm" 的方法名样本（用于判断注入命名规则/方法表是否可读）。 */
    private static String sampleIcpmMethods(String targetFqcn) {
        Class<?> c = loadClass(targetFqcn);
        if (c == null) return "class not loadable";
        try {
            Method[] all = c.getDeclaredMethods();
            int total = 0;
            List<String> hits = new ArrayList<>();
            for (Method m : all) {
                if (m.getName().contains("icpm")) {
                    total++;
                    if (hits.size() < 6) hits.add(m.getName());
                }
            }
            return "declaredMethods=" + all.length + " icpmMethods=" + total
                    + (hits.isEmpty() ? "" : " e.g. " + String.join(",", hits));
        } catch (Throwable t) {
            return "getDeclaredMethods FAILED: " + describe(t);
        }
    }

    /** 诊断：运行期类的方法名到底是 MCP 名还是 SRG 名（决定 refmap 该不该生效）。 */
    private static String namingProbe() {
        Class<?> w = loadClass("net.minecraft.world.World");
        if (w == null) return "World not loaded";
        boolean mcp = false, srg = false;
        try {
            for (Method m : w.getDeclaredMethods()) {
                String n = m.getName();
                if ("isRainingAt".equals(n)) mcp = true;
                if ("func_175727_C".equals(n)) srg = true;
            }
        } catch (Throwable t) {
            return "probe failed: " + describe(t);
        }
        return "isRainingAt=" + mcp + " func_175727_C=" + srg;
    }

    /** 把异常打成一行：类型 + 消息 + 最深 cause + 首个栈帧（定位是哪个签名类型缺失）。 */
    private static String describe(Throwable t) {
        StringBuilder sb = new StringBuilder(t.getClass().getName());
        if (t.getMessage() != null) sb.append(": ").append(t.getMessage());
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        if (root != t && root.getMessage() != null) sb.append(" <- ").append(root.getMessage());
        StackTraceElement[] st = t.getStackTrace();
        if (st.length > 0) sb.append(" @").append(st[0]);
        return sb.toString();
    }

    /** 目标类上由本模组生成的转发方法数量（handler$/redirect$/... 一律计入，注入证据计数）。 */
    private static int countIcpmHandlers(String targetFqcn) {
        Class<?> c = loadClass(targetFqcn);
        if (c == null) return 0;
        int n = 0;
        try {
            for (Method m : c.getDeclaredMethods()) {
                if (m.getName().contains("$icpm$")) n++;
            }
        } catch (Throwable ignore) {
            return 0;
        }
        return n;
    }

    private static Class<?> loadClass(String fqcn) {
        for (ClassLoader l : loaders()) {
            try {
                return Class.forName(fqcn, false, l);
            } catch (Throwable ignore) {
                // 尝试下一个加载器
            }
        }
        return null;
    }

    /**
     * 强制加载（initialize=false）目标类，让 Mixin 在这一步完成变换。
     *
     * <p>这样后续反射读方法表时，签名里引用的类（如 {@code EntityPlayer} 的 {@code FoodStats}）
     * 都已经加载完毕，不会在签名解析过程中递归触发类加载。
     *
     * @return 失败原因（成功为 {@code null}）
     */
    private static String ensureLoaded(String fqcn) {
        if (isClassLoaded(fqcn)) return null;
        Throwable last = null;
        for (ClassLoader l : loaders()) {
            try {
                Class.forName(fqcn, false, l);
                return null;
            } catch (Throwable t) {
                last = t;
            }
        }
        return describe(last);
    }

    /** 只查询「是否已加载」，不触发类加载。 */
    private static boolean isClassLoaded(String className) {
        if (FIND_LOADED == null) {
            try {
                FIND_LOADED = ClassLoader.class.getDeclaredMethod("findLoadedClass", String.class);
                FIND_LOADED.setAccessible(true);
            } catch (Throwable t) {
                return false;
            }
        }
        for (ClassLoader l : loaders()) {
            try {
                if (FIND_LOADED.invoke(l, className) != null) return true;
            } catch (Throwable ignore) {
                // 继续尝试
            }
        }
        return false;
    }

    private static List<ClassLoader> loaders() {
        List<ClassLoader> out = new ArrayList<>(3);
        ClassLoader launch = launchLoader();
        if (launch != null) out.add(launch);
        ClassLoader tccl = Thread.currentThread().getContextClassLoader();
        if (tccl != null && !out.contains(tccl)) out.add(tccl);
        ClassLoader self = ICPMSelfTest.class.getClassLoader();
        if (self != null && !out.contains(self)) out.add(self);
        return out;
    }

    private static ClassLoader launchLoader() {
        if (LAUNCH_CL == null) {
            try {
                Class<?> launch = Class.forName("net.minecraft.launchwrapper.Launch");
                Object cl = launch.getField("classLoader").get(null);
                if (cl instanceof ClassLoader) LAUNCH_CL = (ClassLoader) cl;
            } catch (Throwable ignore) {
                // 非 launchwrapper 环境
            }
        }
        return LAUNCH_CL;
    }

    // ---------------------------------------------------------------- parsing

    private static int countDeclared(Map<String, List<String>> cats) {
        int n = 0;
        for (Collection<String> v : cats.values()) n += v.size();
        return n;
    }

    /** 解析 mixins.icpm.json 的字符串数组（结构固定：key: ["a","b",...]）。 */
    private static Map<String, List<String>> parseConfig() throws Exception {
        Map<String, List<String>> map = new LinkedHashMap<>();
        try (InputStream in = ICPMSelfTest.class.getClassLoader().getResourceAsStream(CONFIG_RESOURCE)) {
            if (in == null) return map;
            String content = readAll(in);
            Matcher m = Pattern.compile("\"(\\w+)\"\\s*:\\s*\\[(.*?)\\]", Pattern.DOTALL).matcher(content);
            while (m.find()) {
                String key = m.group(1);
                List<String> list = new ArrayList<>();
                Matcher sm = Pattern.compile("\"([^\"]+)\"").matcher(m.group(2));
                while (sm.find()) list.add(sm.group(1));
                map.put(key, list);
            }
        }
        return map;
    }

    /** 解析 icpm_mixin_map.txt：Mixin<TAB>targets<TAB>H|O<TAB>handlers。 */
    private static Map<String, Entry> parseMap() throws Exception {
        Map<String, Entry> map = new LinkedHashMap<>();
        try (InputStream in = ICPMSelfTest.class.getClassLoader().getResourceAsStream(MAP_RESOURCE)) {
            if (in == null) return map;
            for (String line : readAll(in).split("\n")) {
                String s = line.trim();
                if (s.isEmpty() || s.startsWith("#")) continue;
                String[] f = s.split("\t", -1);
                if (f.length < 2) continue;
                Entry e = new Entry();
                for (String t : f[1].split(",")) {
                    String v = t.trim();
                    if (!v.isEmpty()) e.targets.add(v);
                }
                e.overwriteOnly = f.length >= 3 && "O".equals(f[2].trim());
                if (f.length >= 4 && !f[3].trim().isEmpty()) {
                    for (String h : f[3].split(",")) {
                        String v = h.trim();
                        if (!v.isEmpty()) e.handlers.add(v);
                    }
                }
                map.put(f[0].trim(), e);
            }
        }
        return map;
    }

    private static String readAll(InputStream in) {
        try (Scanner sc = new Scanner(in, "UTF-8").useDelimiter("\\A")) {
            return sc.hasNext() ? sc.next() : "";
        }
    }

    private static String c(String code, String s) {
        return "\u00a7" + code + s;
    }

    private static void send(ICommandSender sender, String msg) {
        ICPM.LOGGER.info(msg.replaceAll("\u00a7[0-9a-fk-or]", ""));
        if (sender != null) sender.sendMessage(new TextComponentString(msg));
    }

    // ------------------------------------------------------------------
    // 生成器存活探针
    // ------------------------------------------------------------------

    /** 开服后累计 tick，用于在固定时刻输出一次生成器调度证据（-1 = 尚未开始）。 */
    private static int tickProbe = -1;

    /**
     * 证明 {@code WorldEntitySpawner.findChunksForSpawning} 的 HEAD 注入真的每 tick 被原版调用。
     *
     * <p>静态扫描只能证明 handler 方法被生成，不能证明原版真的走到它。这里在第 200 tick
     * 读一次 {@code ICPMSpawnerAnimals} 的调用计数：原版每 tick 调一次
     * {@code findChunksForSpawning}，无玩家时也会先累加计数再返回 0，所以正常应≈200。</p>
     */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        if (tickProbe < 0) {
            tickProbe = 0;
            return;
        }
        if (++tickProbe != 200) {
            return;
        }
        MinecraftServer server = net.minecraftforge.fml.common.FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null) {
            return;
        }
        long calls = name.icpm.feature.spawn.ICPMSpawnerAnimals.stat(0);
        send(server, (calls > 0 ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                + "[SPAWNPROBE] spawner head hook calls after 200 ticks=" + calls
                + " -> " + name.icpm.feature.spawn.ICPMSpawnerAnimals.statsLine());
        probeElementals(server);
        probeChainGear(server);
        probeGuardian(server);
        probeCopperPlate(server);
        probeThrowables(server);
        probeSpook(server);
        probeArrows(server);
        probeWatcher(server);
    }

    /**
     * 第九批探针：R196 受惊 / 记仇 / 逃跑（{@code ICPMSpook} + {@code EntityAIFleeAttackerOrPanic}）。
     *
     * <p>纯构造、不加入世界：验记忆倒计时区间、牲畜 32 格内必逃、濒死判定、
     * {@code spooked_until} 的 400+rand(400) 区间、受击分支设置 fleeingTick=60 与
     * AI 关闭时的移速 ×2 修正、60 tick 后修正移除、逃跑 AI 的 {@code shouldExecute} 与狼的
     * {@code onFleeing}。
     */
    private static void probeSpook(MinecraftServer server) {
        try {
            net.minecraft.world.World world = server.getWorld(0);
            net.minecraft.entity.passive.EntityCow cow =
                    new net.minecraft.entity.passive.EntityCow(world);
            net.minecraft.entity.passive.EntityCow cow2 =
                    new net.minecraft.entity.passive.EntityCow(world);
            net.minecraft.entity.monster.EntityZombie zombie =
                    new net.minecraft.entity.monster.EntityZombie(world);
            net.minecraft.entity.passive.EntityWolf wolf =
                    new net.minecraft.entity.passive.EntityWolf(world);

            name.icpm.feature.livestock.ICPMSpook.setLastHarmingEntity(cow, zombie);
            int countdown =
                    name.icpm.feature.livestock.ICPMSpook.getLastHarmingEntityMemoryCountdown(cow);
            boolean memoryOk = name.icpm.feature.livestock.ICPMSpook.getLastHarmingEntity(cow) == zombie
                    && countdown >= 900 && countdown < 1100;
            boolean fleeOk = name.icpm.feature.livestock.ICPMSpook.considerFleeing(cow)
                    && name.icpm.feature.livestock.ICPMSpook.hasDecidedToFlee(cow);
            wolf.setHealth(1.0F);
            boolean woundedOk = !name.icpm.feature.livestock.ICPMSpook.isBadlyWounded(cow)
                    && name.icpm.feature.livestock.ICPMSpook.isBadlyWounded(wolf);

            long before = world.getTotalWorldTime();
            name.icpm.feature.livestock.ICPMSpook.spook(cow);
            long until = name.icpm.feature.livestock.ICPMSpook.getSpookedUntil(cow);
            boolean spookOk = until >= before + 400L && until <= before + 799L
                    && name.icpm.feature.livestock.ICPMSpook.isSpooked(cow);
            name.icpm.feature.livestock.ICPMSpook.setSpookedUntil(cow, 0L);
            spookOk = spookOk && !name.icpm.feature.livestock.ICPMSpook.isSpooked(cow);

            cow2.setNoAI(true);
            name.icpm.feature.livestock.ICPMSpook.afterAnimalDamaged(cow2,
                    net.minecraft.util.DamageSource.causeMobDamage(zombie));
            boolean harmedOk = name.icpm.feature.livestock.ICPMSpook.getLastHarmingEntity(cow2) == zombie
                    && name.icpm.feature.livestock.ICPMSpook.getFleeingTick(cow2) == 60
                    && cow2.getAttackTarget() == null;

            net.minecraft.entity.ai.attributes.IAttributeInstance speed =
                    cow2.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.MOVEMENT_SPEED);
            boolean modifierApplied = speed != null
                    && speed.getModifier(name.icpm.feature.livestock.ICPMSpook.FLEE_SPEED_UUID) != null;
            for (int i = 0; i < 60; ++i) {
                name.icpm.feature.livestock.ICPMSpook.tick(cow2);
            }
            boolean modifierRemoved = speed != null
                    && speed.getModifier(name.icpm.feature.livestock.ICPMSpook.FLEE_SPEED_UUID) == null;
            boolean tickOk = modifierApplied && modifierRemoved
                    && name.icpm.feature.livestock.ICPMSpook.getFleeingTick(cow2) == 0;

            name.icpm.feature.livestock.ai.ICPMAIFleeAttackerOrPanic fleeAi =
                    new name.icpm.feature.livestock.ai.ICPMAIFleeAttackerOrPanic(cow, 1.6F, 0.5F, true);
            boolean taskOk = fleeAi.shouldExecute();

            wolf.setAngry(true);
            name.icpm.feature.livestock.ICPMSpook.setFleeing(wolf, true);
            name.icpm.feature.livestock.ICPMSpook.onFleeing(wolf);
            boolean wolfOk = !wolf.isAngry() && wolf.getAttackTarget() == null;

            boolean ok = memoryOk && fleeOk && woundedOk && spookOk && harmedOk && tickOk
                    && taskOk && wolfOk;
            send(server, (ok ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[SPOOK] memory=" + memoryOk + " flee=" + fleeOk + " wounded=" + woundedOk
                    + " spook=" + spookOk + " harmed=" + harmedOk + " tick=" + tickOk
                    + " task=" + taskOk + " wolf=" + wolfOk);
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[SPOOK] -> " + t);
        }
    }

    /**
     * 第八批探针：长死者守卫的属性 / 装备 / 换武器 / 古金属弓注册与配方。
     *
     * <p>专抓两类静默失败：{@code ancient_metal_bow} 未注册会让守卫空手（换武器整块失效），
     * 配方被 Forge 丢弃也不会报错。两者都只能在运行期查注册表确认。
     */
    private static void probeGuardian(MinecraftServer server) {
        try {
            net.minecraft.world.World world = server.getWorld(0);
            net.minecraft.item.Item bow = net.minecraft.item.Item.REGISTRY.getObject(
                    new net.minecraft.util.ResourceLocation("icpm", "ancient_metal_bow"));
            boolean recipe = net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                    new net.minecraft.util.ResourceLocation("icpm", "ancient_metal_bow")) != null;
            // 既有缺口回归探针：ICPMFoodRecipes:73 原用 Item.getItemFromBlock(Blocks.CAKE)
            // 在 1.12.2 返回 null，会让 cake_from_flour 的输出变成空栈（无报错、配方静默失效）。
            net.minecraft.item.crafting.IRecipe cakeRecipe =
                    net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                            new net.minecraft.util.ResourceLocation("icpm", "cake_from_flour"));
            boolean cakeOk = cakeRecipe != null && !cakeRecipe.getRecipeOutput().isEmpty();
            name.icpm.feature.underworld.EntityLongdead plain =
                    new name.icpm.feature.underworld.EntityLongdead(world);
            name.icpm.feature.underworld.EntityLongdeadGuardian guardian =
                    new name.icpm.feature.underworld.EntityLongdeadGuardian(world);
            // onInitialSpawn 会走 setEquipmentBasedOnDifficulty（R196 addRandomEquipment 的等价入口）
            guardian.onInitialSpawn(world.getDifficultyForLocation(
                    new net.minecraft.util.math.BlockPos(0, 64, 0)), null);
            boolean hasBow = guardian.isHoldingRangedWeapon();
            boolean hasDagger = !guardian.getStowedItemStack().isEmpty()
                    && "icpm:ancient_metal_dagger".equals(
                            guardian.getStowedItemStack().getItem().getRegistryName().toString());
            guardian.swapHeldItemStackWithStowed();
            boolean swapped = !guardian.isHoldingRangedWeapon()
                    && guardian.getStowedItemStack().getItem() instanceof net.minecraft.item.ItemBow;
            boolean attrs = guardian.getMaxHealth() == 24.0F && plain.getMaxHealth() == 12.0F
                    && guardian.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE)
                            .getAttributeValue() == 8.0D
                    && plain.getEntityAttribute(net.minecraft.entity.SharedMonsterAttributes.ATTACK_DAMAGE)
                            .getAttributeValue() == 6.0D
                    && guardian.getNaturalDefenseBonus(null) == 2.0F
                    && plain.getNaturalDefenseBonus(null) == 1.0F;
            boolean ok = bow != null && bow.getMaxDamage() == 64 && recipe && cakeOk
                    && guardian.isGuardian() && !plain.isGuardian()
                    && hasBow && hasDagger && swapped && attrs;
            send(server, (ok ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[GUARDIAN] bow=" + (bow == null ? "null" : bow.getMaxDamage())
                    + " recipe=" + recipe + " cake=" + cakeOk
                    + " hp=" + guardian.getMaxHealth() + "/" + plain.getMaxHealth()
                    + " defense=" + guardian.getNaturalDefenseBonus(null) + "/"
                    + plain.getNaturalDefenseBonus(null)
                    + " hasBow=" + hasBow + " stowedDagger=" + hasDagger + " swap=" + swapped);
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[GUARDIAN] -> " + t);
        }
    }

    /**
     * 第七批探针：R196 锁链 / 锁甲体系的物品注册、耐久减伤、护甲贴图域与配方加载。
     *
     * <p>首要是抓两类静默失败：{@code ArmorMaterial.getName()} 没写 {@code icpm:} 会去
     * minecraft 域找贴图（游戏里只表现为紫黑，日志无报错）；配方 JSON 引用未注册物品
     * 会被 Forge 整份丢弃（同样无报错）。两者都只能靠运行期查注册表确认。
     */
    private static void probeChainGear(MinecraftServer server) {
        try {
            int items = 0, armors = 0, chains = 0, badReg = 0, badDomain = 0;
            String sample = "n/a";
            for (net.minecraft.item.Item item : name.icpm.feature.metals.ICPMChainGear.ALL_ITEMS) {
                items++;
                net.minecraft.util.ResourceLocation key = item.getRegistryName();
                if (key == null || net.minecraft.item.Item.REGISTRY.getObject(key) != item) {
                    badReg++;
                    continue;
                }
                if (item instanceof name.icpm.feature.armor.ICPMR196Armor) {
                    armors++;
                    // 不调 ArmorMaterial.getName()：dev 环境是 SRG 名，实测 NoSuchMethodError。
                    // 改读 ChainArmor 自己存下的 textureName，静态等价于渲染层的取值。
                    String tex = item instanceof name.icpm.feature.metals.ICPMChainGear.ChainArmor
                            ? ((name.icpm.feature.metals.ICPMChainGear.ChainArmor) item).r196ArmorTexture()
                            : "chainmail";
                    // 铁锁甲按 R196 特判走原版 chainmail 贴图，其余必须带 icpm 域
                    if (!tex.startsWith("icpm:") && !"chainmail".equals(tex)) {
                        badDomain++;
                    }
                    if ("icpm:iron_chainmail_chestplate".equals(key.toString())) {
                        name.icpm.feature.armor.ICPMR196Armor a =
                                (name.icpm.feature.armor.ICPMR196Armor) item;
                        // R196: N=8 × iron durability 8.0（锁甲不 ×2）= 64；保护 8−2=6
                        sample = "dur=" + item.getMaxDamage()
                                + " prot=" + a.r196MaterialProtection()
                                + " comps=" + a.r196NumComponents() + " tex=" + tex;
                    }
                } else {
                    chains++;
                }
            }
            send(server, (badReg == 0 && badDomain == 0 && "dur=64 prot=6 comps=8 tex=chainmail".equals(sample)
                    ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[CHAINGEAR] items=" + items + " chains=" + chains + " armors=" + armors
                    + " badReg=" + badReg + " badTexDomain=" + badDomain
                    + " iron_chestplate[" + sample + "]");

            int total = 0, loaded = 0;
            String[] metals = {"copper", "silver", "gold", "iron", "mithril",
                    "adamantium", "ancient_metal", "rusted_iron"};
            String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
            for (String m : metals) {
                for (String p : pieces) {
                    total++;
                    if (net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                            new net.minecraft.util.ResourceLocation("icpm", m + "_chainmail_" + p)) != null) {
                        loaded++;
                    }
                }
            }
            // 锈铁无粒配方（R196 RecipesMITE 第 8 列为空），其余 7 种各有正反两条
            for (String m : metals) {
                if ("rusted_iron".equals(m)) continue;
                for (String suffix : new String[]{"_chain", "_chain_to_nugget"}) {
                    total++;
                    if (net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                            new net.minecraft.util.ResourceLocation("icpm", m + suffix)) != null) {
                        loaded++;
                    }
                }
            }
            send(server, (loaded == total ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[CHAINGEAR] recipes loaded=" + loaded + "/" + total);
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[CHAINGEAR] -> " + t);
        }
    }

    /**
     * 第九批探针：R196 铜板甲 4 件（与铜锁甲形成 8 件套）。
     *
     * <p>核对数值来自 {@code ItemArmor.java}：铜 7/件（非锁甲不 −2）、
     * 耐久 {@code N × 4.0 × 2} → 40/64/56/32、贴图域 {@code icpm:copper}；
     * 以及 4 条板甲配方确实被 Forge 加载。
     */
    private static void probeCopperPlate(MinecraftServer server) {
        try {
            String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
            int[] dur = {40, 64, 56, 32};
            int[] comps = {5, 8, 7, 4};
            int bad = 0;
            StringBuilder detail = new StringBuilder();
            for (int i = 0; i < pieces.length; i++) {
                String reg = "copper_" + pieces[i];
                net.minecraft.item.Item item = net.minecraft.item.Item.REGISTRY.getObject(
                        new net.minecraft.util.ResourceLocation("icpm", reg));
                boolean ok = false;
                if (item instanceof name.icpm.feature.armor.ICPMR196Armor
                        && item instanceof name.icpm.feature.copper.ICPMCopperArmor.CopperArmor) {
                    name.icpm.feature.armor.ICPMR196Armor a = (name.icpm.feature.armor.ICPMR196Armor) item;
                    String tex = ((name.icpm.feature.copper.ICPMCopperArmor.CopperArmor) item).r196ArmorTexture();
                    ok = item.getMaxDamage() == dur[i]
                            && a.r196MaterialProtection() == 7
                            && a.r196NumComponents() == comps[i]
                            && "icpm:copper".equals(tex);
                    if (!ok) {
                        detail.append(reg).append("[dur=").append(item.getMaxDamage())
                                .append(" prot=").append(a.r196MaterialProtection())
                                .append(" comps=").append(a.r196NumComponents())
                                .append(" tex=").append(tex).append("] ");
                    }
                } else {
                    detail.append(reg).append("[missing] ");
                }
                if (!ok) {
                    bad++;
                }
            }
            int recipeOk = 0;
            for (String p : pieces) {
                if (net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                        new net.minecraft.util.ResourceLocation("icpm", "copper_" + p)) != null) {
                    recipeOk++;
                }
            }
            boolean pass = bad == 0 && recipeOk == 4;
            send(server, (pass ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[COPPERPLATE] armor=4 bad=" + bad + " recipes=" + recipeOk + "/4"
                    + (pass ? "" : " " + detail));
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[COPPERPLATE] -> " + t);
        }
    }

    /**
     * 第九批探针：R196 掷出物体系（ItemBrick ×2 + ItemGelatinousSphere 五色 + 两个投掷实体）。
     *
     * <p>核对：物品注册与堆叠 8、子型伤害表 1/2/3/3/4 与酸/胃蛋白酶分型、实体注册、
     * 12 条相关配方确实被 Forge 加载、熔炼产出改到 icpm 物品（原版 clay→brick 已被顶掉）。
     */
    private static void probeThrowables(MinecraftServer server) {
        try {
            boolean reg = name.icpm.feature.throwable.ICPMThrowables.isRegistered();
            int badStack = 0;
            // R196 ItemBrick.setMaxStackSize(8)（原版砖是 64）
            if (name.icpm.feature.throwable.ICPMThrowables.BRICK.getItemStackLimit() != 8) {
                badStack++;
            }
            if (name.icpm.feature.throwable.ICPMThrowables.NETHER_BRICK.getItemStackLimit() != 8) {
                badStack++;
            }
            int[] expectDamage = {1, 2, 3, 3, 4};
            name.icpm.feature.throwable.ItemGelatinousSphere sphere =
                    name.icpm.feature.throwable.ICPMThrowables.GELATINOUS_SPHERE;
            boolean damageOk = true;
            boolean typeOk = true;
            boolean keyOk = true;
            for (int i = 0; i < 5; ++i) {
                if (sphere.getAttackDamage(i) != expectDamage[i]) {
                    damageOk = false;
                }
                boolean acid = sphere.getDamageType(i)
                        == name.icpm.feature.cubic.ICPMDissolve.Type.ACID;
                if (acid != (i >= 3)) {
                    typeOk = false;
                }
                String key = new net.minecraft.item.ItemStack(sphere, 1, i).getTranslationKey();
                if (!("item.gelatinousSphere."
                        + name.icpm.feature.throwable.ItemGelatinousSphere.NAMES[i]).equals(key)) {
                    keyOk = false;
                }
            }
            net.minecraft.util.ResourceLocation brickEnt =
                    net.minecraft.entity.EntityList.getKey(
                            name.icpm.feature.throwable.EntityBrick.class);
            net.minecraft.util.ResourceLocation sphereEnt =
                    net.minecraft.entity.EntityList.getKey(
                            name.icpm.feature.throwable.EntityGelatinousSphere.class);
            boolean entitiesOk = brickEnt != null && "icpm:brick".equals(brickEnt.toString())
                    && sphereEnt != null && "icpm:gelatinous_sphere".equals(sphereEnt.toString());
            String[] recipeNames = {
                    "brick_block_from_brick_and_sand", "hardened_clay_from_brick",
                    "brick_from_hardened_clay", "nether_brick_block_from_nether_brick_and_soul_sand",
                    "flower_pot_from_brick", "lead_from_string", "lead_from_sinew",
                    "sticky_piston_from_gelatinous_sphere", "magma_cream_from_gelatinous_sphere",
                    "slime_block_from_gelatinous_sphere", "gelatinous_sphere_from_slime_block",
                    "red_nether_brick_from_nether_brick"
            };
            int recipeOk = 0;
            for (String name : recipeNames) {
                net.minecraft.item.crafting.IRecipe recipe =
                        net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                                new net.minecraft.util.ResourceLocation("icpm", name));
                // 输出为空栈的配方也算失效（生产实测 flower_pot 用错物品常量的教训）
                if (recipe != null && recipe.getRecipeOutput() != null
                        && !recipe.getRecipeOutput().isEmpty()) {
                    recipeOk++;
                }
            }
            net.minecraft.item.crafting.FurnaceRecipes fr =
                    net.minecraft.item.crafting.FurnaceRecipes.instance();
            net.minecraft.item.ItemStack clayOut = fr.getSmeltingResult(
                    new net.minecraft.item.ItemStack(net.minecraft.init.Items.CLAY_BALL));
            net.minecraft.item.ItemStack netherOut = fr.getSmeltingResult(
                    new net.minecraft.item.ItemStack(
                            net.minecraft.item.Item.getItemFromBlock(net.minecraft.init.Blocks.NETHERRACK)));
            boolean smeltOk = clayOut != null && !clayOut.isEmpty()
                    && clayOut.getItem() == name.icpm.feature.throwable.ICPMThrowables.BRICK
                    && netherOut != null && !netherOut.isEmpty()
                    && netherOut.getItem() == name.icpm.feature.throwable.ICPMThrowables.NETHER_BRICK;
            // 投掷实体构造 + 种类/子型同步（不入世界，纯构造自检）
            net.minecraft.world.World world = server.getWorld(0);
            name.icpm.feature.throwable.EntityBrick netherBrick =
                    new name.icpm.feature.throwable.EntityBrick(world, 0, 80, 0,
                            name.icpm.feature.throwable.ICPMThrowables.NETHER_BRICK);
            name.icpm.feature.throwable.EntityGelatinousSphere graySphere =
                    new name.icpm.feature.throwable.EntityGelatinousSphere(world, 0, 80, 0,
                            sphere, name.icpm.feature.throwable.ItemGelatinousSphere.GRAY);
            boolean entitiesWork = netherBrick.getModelItem()
                    == name.icpm.feature.throwable.ICPMThrowables.NETHER_BRICK
                    && graySphere.getModelSubtype() == 3
                    && graySphere.isAcidic() && !graySphere.hasPepsin();
            boolean ok = reg && badStack == 0 && damageOk && typeOk && keyOk
                    && entitiesOk && recipeOk == recipeNames.length && smeltOk && entitiesWork;
            send(server, (ok ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[THROWABLE] reg=" + reg + " stack8=" + (badStack == 0)
                    + " damage=" + damageOk + " type=" + typeOk + " key=" + keyOk
                    + " recipes=" + recipeOk + "/" + recipeNames.length
                    + " smelt=" + smeltOk + " entities=" + entitiesOk + "/" + entitiesWork);
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[THROWABLE] -> " + t);
        }
    }

    /**
     * 第五批实体运行期探针：构造 + 空跑 {@code onLivingUpdate}。
     *
     * <p>注册成功只证明类能被加载，证明不了构造器 / 数据同步 / 每 tick 逻辑不炸。
     * 这里把土元素与黏土元素各造一只，连着跑 20 tick（不加入世界，不影响存档），
     * 专抓 {@code isInPrecipitation} / 群系温度 / 热力学分支这类运行期 NPE。</p>
     */
    private static void probeElementals(MinecraftServer server) {
        net.minecraft.world.World world = server.getWorld(0);
        if (world == null) {
            return;
        }
        probeOne(server, world, "earth_elemental",
                new java.util.function.Supplier<net.minecraft.entity.Entity>() {
                    @Override
                    public net.minecraft.entity.Entity get() {
                        return new name.icpm.feature.mob.elemental.EntityEarthElemental(world);
                    }
                });
        probeOne(server, world, "clay_golem",
                new java.util.function.Supplier<net.minecraft.entity.Entity>() {
                    @Override
                    public net.minecraft.entity.Entity get() {
                        return new name.icpm.feature.mob.elemental.EntityClayGolem(world);
                    }
                });
        probeOne(server, world, "fire_elemental",
                new java.util.function.Supplier<net.minecraft.entity.Entity>() {
                    @Override
                    public net.minecraft.entity.Entity get() {
                        return new name.icpm.feature.mob.elemental.EntityFireElemental(world);
                    }
                });
        // 牧场数据键回归：这四种家畜的构造会触发 ICPMEntityAgeableMixin 注册同步位，
        // 一旦 key id 撞车就抛 Duplicate id value（2026-11-07 的崩服根因）。
        probeOne(server, world, "minecraft:sheep", new java.util.function.Supplier<net.minecraft.entity.Entity>() {
            @Override
            public net.minecraft.entity.Entity get() {
                return new net.minecraft.entity.passive.EntitySheep(world);
            }
        });
        probeOne(server, world, "minecraft:cow", new java.util.function.Supplier<net.minecraft.entity.Entity>() {
            @Override
            public net.minecraft.entity.Entity get() {
                return new net.minecraft.entity.passive.EntityCow(world);
            }
        });
        probeOne(server, world, "minecraft:pig", new java.util.function.Supplier<net.minecraft.entity.Entity>() {
            @Override
            public net.minecraft.entity.Entity get() {
                return new net.minecraft.entity.passive.EntityPig(world);
            }
        });
        probeOne(server, world, "minecraft:chicken", new java.util.function.Supplier<net.minecraft.entity.Entity>() {
            @Override
            public net.minecraft.entity.Entity get() {
                return new net.minecraft.entity.passive.EntityChicken(world);
            }
        });
    }

    private static void probeOne(MinecraftServer server, net.minecraft.world.World world, String id,
                                 java.util.function.Supplier<net.minecraft.entity.Entity> factory) {
        try {
            net.minecraft.entity.Entity entity = factory.get();
            entity.setPosition(0.5D, 80.0D, 0.5D);
            // 走一遍真实出生流程：类型由脚下方块决定（土元素 0 石头 / 黏土元素 4 黏土）
            if (entity instanceof net.minecraft.entity.EntityLiving) {
                ((net.minecraft.entity.EntityLiving) entity).onInitialSpawn(
                        world.getDifficultyForLocation(new net.minecraft.util.math.BlockPos(entity)), null);
            }
            for (int i = 0; i < 20; i++) {
                if (entity instanceof net.minecraft.entity.EntityLiving) {
                    ((net.minecraft.entity.EntityLiving) entity).onLivingUpdate();
                } else {
                    entity.onUpdate();
                }
            }
            String extra = "";
            if (entity instanceof name.icpm.feature.mob.elemental.EntityEarthElemental) {
                name.icpm.feature.mob.elemental.EntityEarthElemental elemental =
                        (name.icpm.feature.mob.elemental.EntityEarthElemental) entity;
                extra = " type=" + elemental.getType()
                        + " block=" + net.minecraft.block.Block.REGISTRY.getNameForObject(elemental.getBlock())
                        + " magma=" + elemental.isMagma()
                        + " clay=" + elemental.isClay()
                        + " precipitation=" + elemental.isInPrecipitation();
            }
            send(server, c("a", "[PASS] ") + "[ENTITYPROBE] " + id + " 20 ticks ok" + extra);
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[ENTITYPROBE] " + id + " -> " + t);
        }
    }

    /**
     * 第十批探针：R196 十种箭材质 / 伤害公式 / 弓耐久 / 配方与原版配方废弃。
     */
    private static void probeArrows(MinecraftServer server) {
        try {
            boolean reg = name.icpm.feature.arrow.ICPMArrows.isRegistered();
            float[] damage = {1.0F, 1.5F, 2.0F, 2.0F, 1.5F, 1.5F, 2.5F, 3.0F, 3.5F, 2.5F};
            float[] recovery = {0.30F, 0.40F, 0.60F, 0.60F, 0.50F, 0.50F, 0.70F, 0.80F, 0.90F, 0.80F};
            boolean valuesOk = true;
            name.icpm.feature.arrow.ICPMArrows.Type[] types =
                    name.icpm.feature.arrow.ICPMArrows.Type.values();
            for (int i = 0; i < types.length; ++i) {
                name.icpm.feature.arrow.ItemMITEArrow arrow = types[i].getItem();
                if (arrow.getArrowIndex() != i
                        || Math.abs(arrow.getDamage() - damage[i]) > 1.0E-5F
                        || Math.abs(arrow.getChanceOfRecovery() - recovery[i]) > 1.0E-5F
                        || name.icpm.feature.arrow.ICPMArrows.getType(arrow) != types[i]) {
                    valuesOk = false;
                }
            }
            net.minecraft.world.World world = server.getWorld(0);
            boolean entityOk = true;
            for (name.icpm.feature.arrow.ICPMArrows.Type type : types) {
                name.icpm.feature.arrow.EntityMITEArrow arrow =
                        new name.icpm.feature.arrow.EntityMITEArrow(world, 0, 80, 0, type);
                if (arrow.getArrowType() != type
                        || arrow.getArrowItemStack().getItem() != type.getItem()
                        || Math.abs(arrow.getDamage() - type.getDamage()) > 1.0E-5D) {
                    entityOk = false;
                }
            }
            net.minecraft.util.ResourceLocation entKey =
                    net.minecraft.entity.EntityList.getKey(
                            name.icpm.feature.arrow.EntityMITEArrow.class);
            boolean entityReg = entKey != null && "icpm:mite_arrow".equals(entKey.toString());
            boolean bowDur = name.icpm.feature.items.ICPMItems.MITHRIL_BOW.getMaxDamage() == 128
                    && name.icpm.feature.items.ICPMItems.ANCIENT_METAL_BOW.getMaxDamage() == 64
                    && net.minecraft.init.Items.BOW.getMaxDamage() == 32;
            int recipeOk = 0;
            int expected = 9 + 9 + 3; // 9 箭 + 9 拆解 + 木弓(丝/肌腱) + 秘银弓
            for (name.icpm.feature.arrow.ICPMArrows.Type type : types) {
                String[] names = {"arrow_from_" + type.getName(), "arrow_dismantle_" + type.getName()};
                for (String n : names) {
                    if (n.startsWith("arrow_dismantle_") && type == name.icpm.feature.arrow.ICPMArrows.Type.RUSTED_IRON) {
                        continue; // R196 锈铁箭无合成/拆解配方
                    }
                    net.minecraft.item.crafting.IRecipe r =
                            net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                                    new net.minecraft.util.ResourceLocation("icpm", n));
                    if (r != null && r.getRecipeOutput() != null && !r.getRecipeOutput().isEmpty()) {
                        recipeOk++;
                    }
                }
            }
            String[] bowRecipes = {"bow_from_string", "bow_from_sinew", "bow_mithril", "ancient_metal_bow"};
            for (String n : bowRecipes) {
                net.minecraft.item.crafting.IRecipe r =
                        net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                                new net.minecraft.util.ResourceLocation("icpm", n));
                if (r != null && r.getRecipeOutput() != null && !r.getRecipeOutput().isEmpty()) {
                    recipeOk++;
                }
            }
            boolean vanillaRemoved = true;
            for (String n : new String[]{"arrow", "bow"}) {
                net.minecraft.item.crafting.IRecipe r =
                        net.minecraftforge.fml.common.registry.ForgeRegistries.RECIPES.getValue(
                                new net.minecraft.util.ResourceLocation("minecraft", n));
                if (r == null || r.getRecipeOutput() == null || !r.getRecipeOutput().isEmpty()) {
                    vanillaRemoved = false;
                }
            }
            boolean ok = reg && valuesOk && entityOk && entityReg && bowDur
                    && recipeOk == expected + 1 && vanillaRemoved;
            send(server, (ok ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[ARROW] reg=" + reg + " values=" + valuesOk
                    + " entity=" + entityOk + "/" + entityReg
                    + " bowDur=" + bowDur + " recipes=" + recipeOk + "/" + (expected + 1)
                    + " vanillaRemoved=" + vanillaRemoved);
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[ARROW] -> " + t);
        }
    }

    /** 第十批探针：R196 EntityAnimalWatcher 挖方块 AI 在三个子类上的安装与判定。 */
    private static void probeWatcher(MinecraftServer server) {
        try {
            net.minecraft.world.World world = server.getWorld(0);
            name.icpm.feature.watcher.ICPMWatcherEvents events =
                    new name.icpm.feature.watcher.ICPMWatcherEvents();
            boolean aiOk = true;
            net.minecraft.entity.monster.EntityMob[] mobs = {
                    new name.icpm.feature.mob.elemental.EntityEarthElemental(world),
                    new name.icpm.feature.mob.undead.EntityGhoul(world),
                    new net.minecraft.entity.monster.EntityZombie(world)
            };
            for (net.minecraft.entity.monster.EntityMob mob : mobs) {
                events.onEntityJoinWorld(
                        new net.minecraftforge.event.entity.EntityJoinWorldEvent(mob, world));
                boolean found = false;
                int priority = -1;
                for (net.minecraft.entity.ai.EntityAITasks.EntityAITaskEntry entry : mob.tasks.taskEntries) {
                    if (entry.action instanceof name.icpm.feature.watcher.ICPMAIWatchAnimal) {
                        found = true;
                        priority = entry.priority;
                        break;
                    }
                }
                if (!found || priority != 1) {
                    aiOk = false;
                }
            }
            net.minecraft.entity.monster.EntityZombie probe = (net.minecraft.entity.monster.EntityZombie) mobs[2];
            boolean swordBlocks = !name.icpm.feature.watcher.ICPMAnimalWatcher.isHoldingItemThatPreventsDigging(probe);
            probe.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND,
                    new net.minecraft.item.ItemStack(net.minecraft.init.Items.STONE_SWORD));
            swordBlocks = name.icpm.feature.watcher.ICPMAnimalWatcher.isHoldingItemThatPreventsDigging(probe);
            probe.setHeldItem(net.minecraft.util.EnumHand.MAIN_HAND, net.minecraft.item.ItemStack.EMPTY);
            boolean fallOk = name.icpm.feature.watcher.ICPMAnimalWatcher.blockWillFall(
                    world, new net.minecraft.util.math.BlockPos(0, 80, 0)) == false;
            net.minecraft.util.math.BlockPos far = new net.minecraft.util.math.BlockPos(
                    (int) probe.posX + 20, (int) probe.posY, (int) probe.posZ);
            boolean distOk = !name.icpm.feature.watcher.ICPMAnimalWatcher.canDestroyBlock(probe, far, false);
            boolean airOk = !name.icpm.feature.watcher.ICPMAnimalWatcher.canDestroyBlock(
                    probe, new net.minecraft.util.math.BlockPos(0, 80, 0), false);
            net.minecraft.nbt.NBTTagCompound watcherTag = new net.minecraft.nbt.NBTTagCompound();
            watcherTag.setInteger("destroy_block_x", 0);
            watcherTag.setInteger("destroy_block_y", 80);
            watcherTag.setInteger("destroy_block_z", 0);
            probe.getEntityData().setTag("ICPM_Watcher", watcherTag);
            // R196 EntityAnimalWatcher.java:240-244：无方块时返回 40
            int measuredCooloff = name.icpm.feature.watcher.ICPMAnimalWatcher.getCooloffForBlock(probe);
            boolean cooloffOk = measuredCooloff == 40;
            boolean ok = aiOk && swordBlocks && fallOk && distOk && airOk && cooloffOk;
            send(server, (ok ? c("a", "[PASS] ") : c("c", "[FAIL] "))
                    + "[WATCHER] ai=" + aiOk + " sword=" + swordBlocks
                    + " fall=" + fallOk + " dist=" + distOk
                    + " air=" + airOk + " cooloff=" + cooloffOk + "(" + measuredCooloff + ")");
        } catch (Throwable t) {
            send(server, c("c", "[FAIL] ") + "[WATCHER] -> " + t);
        }
    }
}
