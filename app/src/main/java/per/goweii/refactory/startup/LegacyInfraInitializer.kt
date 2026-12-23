package per.goweii.refactory.startup

import android.app.Application
import android.content.Context
import androidx.startup.Initializer
import per.goweii.refactory.log.AppLogger
import per.goweii.refactory.runtime.ProcessManager
import per.goweii.swipeback.SwipeBack
import per.goweii.swipeback.SwipeBackDirection
import per.goweii.wanandroid.data.remote.WanCache
import per.goweii.wanandroid.db.WanDb

/**
 * 现有业务基础设施初始化器（SwipeBack、Room、WanCache）。
 *
 * 仅在主进程执行；旧版阅读模式资源预加载已由 `WanReaderRuleRegistry` 替代并移除。
 */
class LegacyInfraInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val appContext = context.applicationContext
        if (!ProcessManager.isMainProcess(appContext)) {
            return
        }

        (appContext as? Application)?.let { application ->
            SwipeBack.getInstance().init(application)
            SwipeBack.getInstance().swipeBackDirection = SwipeBackDirection.RIGHT
            SwipeBack.getInstance().swipeBackTransformer = null
        }

        WanDb.init(appContext)
        WanCache.init()
        AppLogger.d("LegacyInfraInitializer completed", tag = TAG)
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = listOf(
        AppLifecycleInitializer::class.java,
        NetworkInitializer::class.java,
    )

    private companion object {
        const val TAG = "LegacyInfraInitializer"
    }
}
