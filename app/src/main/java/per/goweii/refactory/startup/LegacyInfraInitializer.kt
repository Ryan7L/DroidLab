package per.goweii.refactory.startup

import android.app.Application
import android.content.Context
import androidx.startup.Initializer
import com.scwang.smart.refresh.footer.ClassicsFooter
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import per.goweii.refactory.log.AppLogger
import per.goweii.refactory.runtime.ProcessManager
import per.goweii.swipeback.SwipeBack
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.wanandroid.core.web.cache.ReadingModeManager
import per.goweii.wanandroid.data.remote.WanCache
import per.goweii.wanandroid.db.WanDb
import per.goweii.wanandroid.widget.refresh.ShiciRefreshHeader

/**
 * 现有业务基础设施初始化器（SmartRefreshLayout、SwipeBack、Room、WanCache 与异步阅读模式资源预加载）。
 *
 * 仅在主进程执行；耗时 I/O（[ReadingModeManager.setup]）通过协程异步执行，不阻塞冷启动主线程。
 */
class LegacyInfraInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val appContext = context.applicationContext
        if (!ProcessManager.isMainProcess(appContext)) {
            return
        }

        SmartRefreshLayout.setDefaultRefreshHeaderCreator { ctx, _ -> ShiciRefreshHeader(ctx) }
        SmartRefreshLayout.setDefaultRefreshFooterCreator { ctx, _ -> ClassicsFooter(ctx) }

        (appContext as? Application)?.let { application ->
            SwipeBack.getInstance().init(application)
            SwipeBack.getInstance().swipeBackDirection = SwipeBackDirection.RIGHT
            SwipeBack.getInstance().swipeBackTransformer = null
        }

        WanDb.init(appContext)
        WanCache.init()

        asyncScope.launch {
            runCatching { ReadingModeManager.setup() }
                .onFailure { AppLogger.e("ReadingModeManager.setup failed", it, tag = TAG) }
        }
        AppLogger.d("LegacyInfraInitializer completed", tag = TAG)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        AppLifecycleInitializer::class.java,
        NetworkInitializer::class.java,
    )

    private companion object {
        const val TAG = "LegacyInfraInitializer"
        val asyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
