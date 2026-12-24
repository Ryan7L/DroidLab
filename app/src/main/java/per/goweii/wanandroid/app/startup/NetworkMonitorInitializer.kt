package per.goweii.wanandroid.app.startup

import android.content.Context
import androidx.startup.Initializer
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.core.network.NetworkMonitor
import per.goweii.wanandroid.app.runtime.ProcessManager

/**
 * 全局网络连接状态监控初始化器。
 *
 * 返回唯一的 [NetworkMonitor] 单例，供 [NetworkInitializer] 与业务层通过 App Startup 缓存复用。
 * 仅在主进程注册系统默认网络回调，避免多进程重复监听。
 */
class NetworkMonitorInitializer : Initializer<NetworkMonitor> {

    override fun create(context: Context): NetworkMonitor {
        val appContext = context.applicationContext
        val monitor = NetworkMonitor(appContext)
        if (ProcessManager.isMainProcess(appContext)) {
            monitor.start()
        }
        AppLogger.d("NetworkMonitorInitializer completed", tag = TAG)
        return monitor
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        LoggerInitializer::class.java,
    )

    private companion object {
        const val TAG = "NetworkMonitorInitializer"
    }
}
