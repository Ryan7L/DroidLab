package per.goweii.wanandroid.startup

import android.app.Application
import android.content.Context
import androidx.lifecycle.ProcessLifecycleInitializer
import androidx.startup.Initializer
import per.goweii.wanandroid.log.AppLogger
import per.goweii.wanandroid.runtime.ActivityStackManager
import per.goweii.wanandroid.runtime.AppManager
import per.goweii.wanandroid.runtime.ProcessManager
import per.goweii.wanandroid.core.CoreInit
import per.goweii.wanandroid.core.theme.SkinManager
import per.goweii.wanandroid.core.theme.ThemeModeManager
import per.goweii.wanandroid.utils.GrayFilterHelper
import per.goweii.wanandroid.utils.UserUtils

/**
 * 应用前后台监听（[AppManager]）、Activity 栈管理（[ActivityStackManager]）与主题初始化器。
 *
 * 显式声明依赖 [ProcessLifecycleInitializer]，确保 `ProcessLifecycleOwner` 在挂载监听前已完成初始化。
 */
class AppLifecycleInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val application = context.applicationContext as? Application
        if (application == null) {
            AppLogger.w("无法获取 Application 实例，跳过 AppLifecycleInitializer", tag = TAG)
            return
        }
        AppManager.init(application)
        ActivityStackManager.init(application)

        if (ProcessManager.isMainProcess(application)) {
            ThemeModeManager.applyMode(application)
            GrayFilterHelper.attach(application)
            CoreInit.getInstance().setThemeInitializer(SkinManager::applyTo)
            CoreInit.getInstance().onGoLoginCallback =
                per.goweii.wanandroid.core.util.listener.SimpleCallback { activity ->
                    UserUtils.getInstance().doIfLogin(activity)
                }
        }
        AppLogger.d("AppLifecycleInitializer completed", tag = TAG)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        LoggerInitializer::class.java,
        ProcessLifecycleInitializer::class.java,
    )

    private companion object {
        const val TAG = "AppLifecycleInitializer"
    }
}
