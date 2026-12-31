package per.goweii.wanandroid.app.startup

import android.app.Application
import android.content.Context
import androidx.startup.Initializer
import per.goweii.wanandroid.BuildConfig
import per.goweii.wanandroid.app.runtime.AppManager
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.core.crash.AppCrashHandler
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.feature.main.activity.CrashActivity

/**
 * 基础日志、全局 Context 工具与崩溃捕获初始化器（依赖图根节点，最先执行）。
 *
 * 在主进程与辅助进程均安全执行，确保所有进程都能输出日志与捕获异常。
 */
class LoggerInitializer : Initializer<Unit> {
    
    override fun create(context: Context) {
        val appContext = context.applicationContext
        (appContext as? Application)?.let { application ->
            AppManager.attach(application)
            AppCrashHandler.initialize(application, CrashActivity::class.java)
        }
        val processName = ProcessManager.getCurrentProcessName(appContext)
        AppLogger.init(
            context = appContext,
            isDebug = BuildConfig.DEBUG,
            enableFileLog = BuildConfig.DEBUG,
        )
        AppLogger.d(TAG) {
            "LoggerInitializer completed (process=$processName, pid=${ProcessManager.PID})"
        }
    }
    
    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
    
    private companion object {
        const val TAG = "LoggerInitializer"
    }
}
