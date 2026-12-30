package name.icpm.common

/**
 * ICPM 开发模式（dev mode）—— 唯一的“作弊后门”，**默认关闭**（Forge 1.20.1 移植）。
 *
 * 开启方式只有一种：JVM 启动参数 `-Dicpm.devMode=true`。配置文件与游戏内命令都无法开启。
 * 关闭（默认）时按 R196 语义禁用一切非生存玩法；开启后上述限制全部解除，且不改动玩家游戏模式。
 */
object ICPMDevMode {

    /** JVM 启动参数名：`-Dicpm.devMode=true`。 */
    const val PROPERTY = "icpm.devMode"

    /** 测试 / 内部强制值（null = 不强制，走正常判定）。 */
    private var forced: Boolean? = null

    /** dev 模式是否开启（**只看 JVM 参数**；配置文件不参与判定）。 */
    fun isEnabled(): Boolean {
        forced?.let { return it }
        return System.getProperty(PROPERTY, "false").trim().toBoolean()
    }

    /** 仅供测试使用：强制 dev 模式取值（传 null 取消强制）。 */
    fun forceForTesting(value: Boolean?) {
        forced = value
    }
}
