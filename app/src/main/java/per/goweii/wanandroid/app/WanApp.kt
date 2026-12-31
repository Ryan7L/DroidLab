package per.goweii.wanandroid.app

import android.app.Application
import androidx.startup.AppInitializer
import per.goweii.wanandroid.app.di.AppContainer
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.app.startup.LoggerInitializer

/**
 * 应用入口 Application。
 *
 * 主进程启动期初始化已统一交由 Jetpack App Startup（`AppStartupInitializer`）
 * 按依赖图自动调度，进程级生命周期由 `AppManager` / `ActivityStackManager` 承担；
 * 此处仅负责提供手动 DI 容器 [AppContainer]，并在辅助进程补齐日志/崩溃初始化。
 */
class WanApp : Application() {
    
    @Volatile
    private var _appContainer: AppContainer? = null
    
    val appContainer: AppContainer
        get() = _appContainer ?: synchronized(this) {
            _appContainer ?: AppContainer(this).also { _appContainer = it }
        }
    
    override fun onCreate() {
        super.onCreate()
        if (!ProcessManager.isMainProcess(this)) {
            AppInitializer.getInstance(this).initializeComponent(LoggerInitializer::class.java)
        }
    }
}
