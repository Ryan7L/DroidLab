package per.goweii.wanandroid.app.startup

import android.content.Context
import androidx.startup.Initializer
import per.goweii.wanandroid.core.log.AppLogger
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.db.WanDb

/**
 * 现有业务基础设施初始化器（Room 数据库）。
 */
class LegacyInfraInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val appContext = context.applicationContext
        if (!ProcessManager.isMainProcess(appContext)) {
            return
        }

        WanDb.init(appContext)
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
