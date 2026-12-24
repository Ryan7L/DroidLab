package per.goweii.wanandroid.ui

import android.graphics.Bitmap
import android.view.View
import android.widget.FrameLayout
import androidx.core.view.drawToBitmap
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.RecyclerView
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R
import per.goweii.wanandroid.app.di.viewModelFactory
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.FlowEventBus
import per.goweii.wanandroid.data.remote.api.WanApi
import per.goweii.wanandroid.data.remote.dto.wan.ArticleDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.data.repository.ProjectRepository
import per.goweii.wanandroid.feature.knowledge.fragment.KnowledgeArticleFragment
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleViewModel
import per.goweii.wanandroid.feature.project.fragment.ProjectArticleFragment
import per.goweii.wanandroid.feature.project.viewmodel.ProjectArticleViewModel
import per.goweii.wanandroid.ui.state.MultiStateView
import per.goweii.wanandroid.ui.state.MultiStateView.ViewState
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain
import java.io.File
import java.lang.reflect.Proxy

/** 在真正的 Fragment 中使用固定响应，不依赖服务端数据和登录态。 */
class ArticleListScreenTest {
    @Test
    fun projectAndKnowledgeRetryAndResume() = runBlocking {
        val activity = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                val host = FrameLayout(activity).apply { id = View.generateViewId() }
                activity.addContentView(host, FrameLayout.LayoutParams(-1, -1))
                val manager = activity.supportFragmentManager
                for (screen in listOf(ProjectArticleFragment.create(20, 0), KnowledgeArticleFragment.create(20, 0))) {
                    val pages = mutableListOf<Int>()
                    val api = fakeApi(pages)
                    val bus = FlowEventBus<AppEvent>()
                    val articles = ArticleRepository(api, bus)
                    // 在首个视图创建前为该 Fragment 提供独立的 ViewModel。
                    manager.beginTransaction().add(host.id, screen)
                        .setMaxLifecycle(screen, Lifecycle.State.CREATED).commitNow()
                    val firstPage = if (screen is ProjectArticleFragment) {
                        ViewModelProvider(screen, viewModelFactory {
                            ProjectArticleViewModel(20, ProjectRepository(api), articles, bus)
                        })[ProjectArticleViewModel::class.java]
                        1
                    } else {
                        ViewModelProvider(screen, viewModelFactory {
                            KnowledgeArticleViewModel(20, KnowledgeRepository(api), articles, bus)
                        })[KnowledgeArticleViewModel::class.java]
                        0
                    }
                    manager.beginTransaction().setMaxLifecycle(screen, Lifecycle.State.STARTED).commitNow()
                    assertTrue(pages.isEmpty())
                    manager.beginTransaction().setMaxLifecycle(screen, Lifecycle.State.RESUMED).commitNow()
                    val state = screen.requireView().findViewById<MultiStateView>(R.id.msv)
                    val list = screen.requireView().findViewById<RecyclerView>(R.id.rv)
                    for (expected in listOf(ViewState.ERROR, ViewState.EMPTY, ViewState.CONTENT)) {
                        withTimeout(8000) {
                            while (!state.isLaidOut || state.isLayoutRequested || state.viewState != expected ||
                                (expected == ViewState.CONTENT && !list.rowsReady()) ||
                                (expected != ViewState.CONTENT && state.getView(expected)?.isLaidOut != true)
                            ) delay(16)
                        }
                        if (expected != ViewState.CONTENT) delay(550) // 保留空态和错误态点击防抖间隔
                        captureIfRequested(screen, expected)
                        if (expected != ViewState.CONTENT) {
                            assertTrue(checkNotNull(state.getView(expected)).performClick())
                        }
                    }
                    assertEquals(2, list.adapter?.itemCount)
                    manager.beginTransaction().setMaxLifecycle(screen, Lifecycle.State.STARTED).commitNow()
                    manager.beginTransaction().setMaxLifecycle(screen, Lifecycle.State.RESUMED).commitNow()
                    assertEquals(List(3) { firstPage }, pages)
                    manager.beginTransaction().remove(screen).commitNow()
                    assertEquals(null, list.adapter)
                }
            } finally {
                activity.finish()
            }
        }
    }

    private fun RecyclerView.rowsReady(): Boolean =
        isShown && childCount == 2 && !hasPendingAdapterUpdates() && !isAnimating &&
            (0 until childCount).all { index ->
                val row = getChildAt(index)
                row.isLaidOut && row.isShown && row.alpha == 1f && row.height > 0
            }

    private fun fakeApi(pages: MutableList<Int>): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader, arrayOf(WanApi::class.java),
    ) { _, method, args ->
        check(method.name == "getProjects" || method.name == "getArticlesByChapter")
        pages += args[0] as Int
        when (pages.size) {
            1 -> WanResponse<Unit>(code = 500, message = "列表加载失败")
            2 -> WanResponse(code = 0, data = PageDto<ArticleDto>(over = true))
            else -> WanResponse(code = 0, data = PageDto(curPage = 1, over = true, datas = listOf(
                ArticleDto(id = 10, title = "DroidLab 测试文章", author = "Android", niceDate = "2026-01-01"),
                ArticleDto(id = 11, title = "长标题换行与列表复用测试 ".repeat(6), collect = true),
            )))
        }
    } as WanApi

    private fun captureIfRequested(screen: Fragment, state: ViewState) {
        if (InstrumentationRegistry.getArguments().getString("capture") != "true") return
        val file = File(screen.requireContext().cacheDir, "${screen.javaClass.simpleName}-$state.png")
        file.outputStream().use { screen.requireView().drawToBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
