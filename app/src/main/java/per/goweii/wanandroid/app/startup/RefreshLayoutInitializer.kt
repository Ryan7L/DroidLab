package per.goweii.wanandroid.app.startup

import android.content.Context
import androidx.startup.Initializer
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import per.goweii.wanandroid.app.di.appContainer
import per.goweii.wanandroid.app.runtime.ProcessManager
import per.goweii.wanandroid.ui.widget.refresh.DroidLabRefreshFooter
import per.goweii.wanandroid.ui.widget.refresh.ShiciRefreshHolder
import per.goweii.wanandroid.ui.widget.refresh.ShiciRefreshHeader

class RefreshLayoutInitializer : Initializer<Unit> {
    override fun create(context: Context) {
        if (!ProcessManager.isMainProcess(context)) return

        // 诗词刷新头通过容器取 PoetryRepository：首次访问即确保 NetworkInitializer/tokenManager 已就绪。
        ShiciRefreshHolder.install(context.appContainer.poetryRepository)

        // 本地内核安装 Footer 时会自动开启加载。显式关闭，避免抢占旧 BRVAH 2 的分页。
        SmartRefreshLayout.setDefaultRefreshInitializer { _, layout -> layout.setEnableLoadMore(false) }
        SmartRefreshLayout.setDefaultRefreshHeaderCreator { ctx, _ -> ShiciRefreshHeader(ctx) }
        SmartRefreshLayout.setDefaultRefreshFooterCreator { ctx, _ -> DroidLabRefreshFooter(ctx) }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()
}
