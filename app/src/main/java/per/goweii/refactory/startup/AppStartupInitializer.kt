package per.goweii.refactory.startup

import android.content.Context
import androidx.startup.Initializer
import per.goweii.refactory.auth.LoginGate
import per.goweii.refactory.event.LegacyEventBridge
import per.goweii.refactory.log.AppLogger
import per.goweii.refactory.runtime.ProcessManager
import per.goweii.wanandroid.feature.login.activity.AuthActivity

/**
 * 应用启动聚合入口（唯一在 `AndroidManifest.xml` 中注册的 Jetpack App Startup 节点）。
 *
 * Jetpack App Startup 会按 `dependencies()` 自动拓扑排序，保证各模块按如下顺序唯一执行一次：
 * ```
 * LoggerInitializer ──┬── ProcessLifecycleInitializer ──▶ AppLifecycleInitializer ──┐
 *                     └── NetworkMonitorInitializer ──▶ NetworkInitializer ─────────┼──▶ LegacyInfraInitializer ──▶ AppStartupInitializer
 * ```
 */
class AppStartupInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        if (ProcessManager.isMainProcess(context)) {
            if (LoginGate.loginStarter == null) {
                LoginGate.loginStarter = { targetContext ->
                    AuthActivity.startQuickLogin(targetContext)
                }
            }
            LegacyEventBridge.install()
        }
        AppLogger.i("All App Startup initializers completed.", tag = TAG)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        AppLifecycleInitializer::class.java,
        NetworkInitializer::class.java,
        LegacyInfraInitializer::class.java,
    )

    private companion object {
        const val TAG = "AppStartupInitializer"
    }
}
