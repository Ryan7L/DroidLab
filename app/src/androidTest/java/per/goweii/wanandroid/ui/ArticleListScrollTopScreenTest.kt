package per.goweii.wanandroid.ui

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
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
import per.goweii.wanandroid.data.remote.dto.wan.ChapterDto
import per.goweii.wanandroid.data.remote.dto.wan.PageDto
import per.goweii.wanandroid.data.remote.response.WanResponse
import per.goweii.wanandroid.data.repository.ArticleRepository
import per.goweii.wanandroid.data.repository.KnowledgeRepository
import per.goweii.wanandroid.data.repository.ProjectRepository
import per.goweii.wanandroid.feature.knowledge.fragment.KnowledgeArticleFragment
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleHostViewModel
import per.goweii.wanandroid.feature.knowledge.viewmodel.KnowledgeArticleViewModel
import per.goweii.wanandroid.feature.project.fragment.ProjectArticleFragment
import per.goweii.wanandroid.feature.project.fragment.ProjectFragment
import per.goweii.wanandroid.feature.project.viewmodel.ProjectArticleViewModel
import per.goweii.wanandroid.feature.project.viewmodel.ProjectViewModel
import per.goweii.wanandroid.ui.state.MultiStateView
import per.goweii.wanandroid.ui.state.MultiStateView.ViewState
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain
import java.lang.reflect.Proxy

/**
 * 第二轮 A0：父容器发起的回顶。
 *
 * 与 [ArticleListScreenTest] 的两行数据、四态截图无关：本用例单独使用足够滚动三屏的数据，
 * 通过真正的 [ProjectFragment] 父 Fragment 与 Activity 作用域 [KnowledgeArticleHostViewModel] 发起回顶。
 */
class ArticleListScrollTopScreenTest {
    @Test
    fun projectCategoryScrollTopFromProjectFragmentHost() = runBlocking {
        val activity = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                val host = FrameLayout(activity).apply { id = View.generateViewId() }
                activity.addContentView(host, FrameLayout.LayoutParams(-1, -1))
                val api = longListApi()
                val bus = FlowEventBus<AppEvent>()
                val repository = ProjectRepository(api)
                val articles = ArticleRepository(api, bus)

                val parent = ProjectFragment()
                val manager = activity.supportFragmentManager
                manager.beginTransaction().add(host.id, parent)
                    .setMaxLifecycle(parent, Lifecycle.State.CREATED).commitNow()
                val parentViewModel = ViewModelProvider(
                    parent,
                    viewModelFactory { ProjectViewModel(repository) },
                )[ProjectViewModel::class.java]
                manager.beginTransaction()
                    .setMaxLifecycle(parent, Lifecycle.State.RESUMED).commitNow()

                // 子 FragmentManager 只会到父 Fragment 的视图里找容器。把占满高度的 ViewPager 隐藏后，
                // 新容器才能在父页面根 LinearLayout 中获得大于 0 的高度。
                val parentRoot = parent.requireView() as ViewGroup
                (parent.requireView().findViewById<View>(R.id.vp).parent as View).visibility = View.GONE
                val container = FrameLayout(activity).apply { id = View.generateViewId() }
                parentRoot.addView(container, android.widget.LinearLayout.LayoutParams(-1, -1))
                val child = ProjectArticleFragment.create(CHAPTER_ID, TAB_POSITION)
                val childManager = parent.childFragmentManager
                childManager.beginTransaction().add(container.id, child)
                    .setMaxLifecycle(child, Lifecycle.State.CREATED).commitNow()
                ViewModelProvider(
                    child,
                    viewModelFactory { ProjectArticleViewModel(CHAPTER_ID, repository, articles, bus) },
                )[ProjectArticleViewModel::class.java]
                childManager.beginTransaction()
                    .setMaxLifecycle(child, Lifecycle.State.RESUMED).commitNow()

                verifyLongListScrollTop(child) { position -> parentViewModel.requestScrollTop(position) }
                assertTrue(parent.isResumed)
                manager.beginTransaction().remove(parent).commitNow()
            } finally {
                activity.finish()
            }
        }
    }

    @Test
    fun knowledgeArticleScrollTopFromActivityScopedHostViewModel() = runBlocking {
        val activity = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                val host = FrameLayout(activity).apply { id = View.generateViewId() }
                activity.addContentView(host, FrameLayout.LayoutParams(-1, -1))
                val api = longListApi()
                val bus = FlowEventBus<AppEvent>()
                val repository = KnowledgeRepository(api)
                val articles = ArticleRepository(api, bus)

                // 与 KnowledgeArticleActivity 相同：宿主 ViewModel 挂在 Activity 的 ViewModelStore 上。
                val hostViewModel = ViewModelProvider(
                    activity,
                    viewModelFactory { KnowledgeArticleHostViewModel(repository) },
                )[KnowledgeArticleHostViewModel::class.java]

                val child = KnowledgeArticleFragment.create(CHAPTER_ID, TAB_POSITION)
                val manager = activity.supportFragmentManager
                manager.beginTransaction().add(host.id, child)
                    .setMaxLifecycle(child, Lifecycle.State.CREATED).commitNow()
                ViewModelProvider(
                    child,
                    viewModelFactory { KnowledgeArticleViewModel(CHAPTER_ID, repository, articles, bus) },
                )[KnowledgeArticleViewModel::class.java]
                manager.beginTransaction()
                    .setMaxLifecycle(child, Lifecycle.State.RESUMED).commitNow()

                verifyLongListScrollTop(child) { position -> hostViewModel.requestScrollTop(position) }
                manager.beginTransaction().remove(child).commitNow()
            } finally {
                activity.finish()
            }
        }
    }

    private suspend fun verifyLongListScrollTop(child: Fragment, requestScrollTop: (Int) -> Unit) {
        val first = child.requireView().findViewById<RecyclerView>(R.id.rv)
        awaitRowsReady(child)
        assertTrue(
            "long list must cover at least three screens",
            first.computeVerticalScrollRange() >= first.height * 3,
        )

        var counter = installCountingLayoutManager(first)
        scrollToBottom(first, counter)
        val scrolled = counter.findFirstVisibleItemPosition()
        assertTrue(scrolled > 0)

        requestScrollTop(TAB_POSITION + 1)
        delay(300)
        assertEquals("wrong tab position must not scroll", scrolled, counter.findFirstVisibleItemPosition())
        assertEquals(0, counter.smoothScrollCalls)

        requestScrollTop(TAB_POSITION)
        withTimeout(5000) {
            while (counter.findFirstVisibleItemPosition() != 0) delay(16)
        }
        assertEquals(1, counter.smoothScrollCalls)

        // 重建视图：detach/attach 销毁并重建视图，ViewModel 保留；只能保留一份回顶订阅。
        val manager = child.parentFragment?.childFragmentManager ?: child.requireActivity().supportFragmentManager
        manager.beginTransaction().detach(child).commitNow()
        manager.beginTransaction().attach(child).commitNow()

        val rebuilt = child.requireView().findViewById<RecyclerView>(R.id.rv)
        awaitRowsReady(child)
        counter = installCountingLayoutManager(rebuilt)
        scrollToBottom(rebuilt, counter)
        val rebuiltScrolled = counter.findFirstVisibleItemPosition()
        assertTrue(rebuiltScrolled > 0)

        requestScrollTop(TAB_POSITION + 1)
        delay(300)
        assertEquals(rebuiltScrolled, counter.findFirstVisibleItemPosition())
        assertEquals(0, counter.smoothScrollCalls)

        requestScrollTop(TAB_POSITION)
        withTimeout(5000) {
            while (counter.findFirstVisibleItemPosition() != 0) delay(16)
        }
        assertEquals("view rebuild must not duplicate scroll subscriptions", 1, counter.smoothScrollCalls)

        requestScrollTop(TAB_POSITION)
        withTimeout(5000) {
            while (counter.smoothScrollCalls < 2) delay(16)
        }
        assertEquals(2, counter.smoothScrollCalls)
    }

    private suspend fun awaitRowsReady(child: Fragment) {
        val state = child.requireView().findViewById<MultiStateView>(R.id.msv)
        val list = child.requireView().findViewById<RecyclerView>(R.id.rv)
        withTimeout(8000) {
            while (state.viewState != ViewState.CONTENT || list.adapter?.itemCount != ROW_COUNT ||
                list.childCount == 0 || list.hasPendingAdapterUpdates() || list.isAnimating ||
                (0 until list.childCount).any { index ->
                    val row = list.getChildAt(index)
                    !row.isLaidOut || !row.isShown || row.alpha != 1f || row.height <= 0
                }
            ) delay(16)
        }
    }

    private fun installCountingLayoutManager(list: RecyclerView): CountingLinearLayoutManager {
        val counter = CountingLinearLayoutManager(list.context)
        list.layoutManager = counter
        return counter
    }

    private suspend fun scrollToBottom(list: RecyclerView, counter: CountingLinearLayoutManager) {
        list.scrollToPosition(list.adapter!!.itemCount - 1)
        withTimeout(5000) {
            while (counter.findFirstVisibleItemPosition() <= 0 || list.isComputingLayout) delay(16)
        }
    }

    private class CountingLinearLayoutManager(context: Context) : LinearLayoutManager(context) {
        var smoothScrollCalls: Int = 0
            private set

        override fun smoothScrollToPosition(recyclerView: RecyclerView, state: RecyclerView.State, position: Int) {
            smoothScrollCalls++
            super.smoothScrollToPosition(recyclerView, state, position)
        }
    }

    private fun longListApi(): WanApi = Proxy.newProxyInstance(
        WanApi::class.java.classLoader, arrayOf(WanApi::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getProjectTree" -> WanResponse(code = 0, data = emptyList<ChapterDto>())
            "getProjects", "getArticlesByChapter" -> WanResponse(
                code = 0,
                data = PageDto(curPage = 1, over = true, datas = longRows()),
            )
            "toString" -> "LongListWanApi"
            "hashCode" -> 0
            else -> throw IllegalArgumentException("Unexpected API call: ${method.name}")
        }
    } as WanApi

    private fun longRows(): List<ArticleDto> = (0 until ROW_COUNT).map { index ->
        ArticleDto(
            id = 1000 + index,
            title = if (index % 4 == 0) "长标题换行与列表复用测试 ".repeat(4).trim() else "DroidLab 长列表测试文章 $index",
            author = "Android",
            niceDate = "2026-01-01",
        )
    }

    private companion object {
        const val CHAPTER_ID = 20
        const val TAB_POSITION = 0
        const val ROW_COUNT = 40
    }
}
