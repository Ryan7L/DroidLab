package per.goweii.refactory.startup

import android.content.Context
import androidx.startup.Initializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import per.goweii.refactory.auth.AuthManager
import per.goweii.refactory.auth.LoginGate
import per.goweii.refactory.event.LegacyEventBridge
import per.goweii.refactory.log.AppLogger
import per.goweii.refactory.runtime.ProcessManager
import per.goweii.refactory.web.policy.WanCookieBridge
import per.goweii.refactory.web.reader.WanArticleStore
import per.goweii.wanandroid.feature.login.activity.AuthActivity

/**
 * 应用启动聚合入口（唯一在 `AndroidManifest.xml` 中注册的 Jetpack App Startup 节点）。
 *
 * Jetpack App Startup 按 dependencies() 排序，确保网络、旧业务和刷新组件各初始化一次。
 */
class AppStartupInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val appContext = context.applicationContext
        if (ProcessManager.isMainProcess(appContext)) {
            if (LoginGate.loginStarter == null) {
                LoginGate.loginStarter = { targetContext ->
                    AuthActivity.startQuickLogin(targetContext)
                }
            }
            LegacyEventBridge.install()
            // 统一接入 AuthManager 登出清理器：同步切换阅读缓存命名空间，再异步清理旧目录与主站 Cookie。
            AuthManager.getInstance().registerLogoutCleaner {
                WanCookieBridge.clearWanCookies()
                WanArticleStore.rotateSessionNamespace(appContext)
                cleanupScope.launch {
                    WanArticleStore.cleanupInactiveCacheDirectories(appContext)
                }
            }
        }
        AppLogger.i("All App Startup initializers completed.", tag = TAG)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        AppLifecycleInitializer::class.java,
        NetworkInitializer::class.java,
        LegacyInfraInitializer::class.java,
        RefreshLayoutInitializer::class.java,
    )

    private companion object {
        const val TAG = "AppStartupInitializer"
        val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
