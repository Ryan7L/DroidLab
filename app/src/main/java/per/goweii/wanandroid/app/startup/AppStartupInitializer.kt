package per.goweii.wanandroid.app.startup

import android.content.Context
import androidx.startup.Initializer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import per.goweii.wanandroid.core.auth.AuthManager
import per.goweii.wanandroid.core.auth.LoginGate
import per.goweii.wanandroid.domain.passcode.PasscodeNavigator
import per.goweii.wanandroid.domain.passcode.PasscodeTarget
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.RetrofitClient
import per.goweii.wanandroid.core.util.file.CacheUtils
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.core.web.policy.WanCookieBridge
import per.goweii.wanandroid.core.web.reader.WanArticleStore
import per.goweii.wanandroid.core.event.LoginNotifier
import per.goweii.wanandroid.core.router.Param
import per.goweii.wanandroid.core.router.Router
import per.goweii.wanandroid.core.router.RouterMap
import per.goweii.wanandroid.core.ext.PACKAGE_QQ
import per.goweii.wanandroid.core.ext.openQQChat
import per.goweii.wanandroid.feature.login.activity.AuthActivity

/**
 * 应用启动聚合入口（唯一在 `AndroidManifest.xml` 中注册的 Jetpack App Startup 节点）。
 *
 * Jetpack App Startup 按 dependencies() 排序，确保网络、数据库和刷新组件各初始化一次。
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
            if (PasscodeNavigator.navigate == null) {
                PasscodeNavigator.navigate = { target ->
                    when (target) {
                        is PasscodeTarget.Web -> Router.routeTo(target.url)
                        is PasscodeTarget.UserProfile -> {
                            RouterMap.USER_PAGE.navigation(Param("id", target.userId.toString()))
                        }

                        is PasscodeTarget.QqContact -> {
                            if (AppManager.isAppInstalled(PACKAGE_QQ)) {
                                appContext.openQQChat(target.qqNumber)
                            }
                        }

                        PasscodeTarget.AboutAuthor -> RouterMap.ABOUT_ME.navigation()
                        PasscodeTarget.Settings -> RouterMap.SETTING.navigation()
                    }
                }
            }
            // 会话失效事件统一转发至 LoginNotifier 唤起登录页
            mainScope.launch {
                AppEventBus.events.collect { event ->
                    if (event is AppEvent.AuthExpired) {
                        LoginNotifier.sendNotLogin()
                    }
                }
            }
            // 统一接入 AuthManager 登出清理器：同步切换阅读缓存命名空间，再异步清理旧目录、HTTP 缓存与主站 Cookie。
            AuthManager.getInstance().registerLogoutCleaner {
                WanCookieBridge.clearWanCookies()
                WanArticleStore.rotateSessionNamespace(appContext)
                cleanupScope.launch {
                    WanArticleStore.cleanupInactiveCacheDirectories(appContext)
                    RetrofitClient.getInstance(appContext).evictHttpCache()
                }
            }
            // 启动后异步裁剪过期临时分享图与历史更新 APK，避免临时目录长期堆积。
            cleanupScope.launch {
                CacheUtils.pruneExpiredTempCaches(appContext)
            }
        }
        AppLogger.i("All App Startup initializers completed.", tag = TAG)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        AppLifecycleInitializer::class.java,
        NetworkInitializer::class.java,
        CoilInitializer::class.java,
        LegacyInfraInitializer::class.java,
        RefreshLayoutInitializer::class.java,
    )

    private companion object {
        const val TAG = "AppStartupInitializer"
        val mainScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
