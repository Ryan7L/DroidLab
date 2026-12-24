package per.goweii.wanandroid.feature.question

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.viewpager2.widget.ViewPager2
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.core.event.AppEvent
import per.goweii.wanandroid.core.event.AppEventBus
import per.goweii.wanandroid.R
import per.goweii.wanandroid.feature.book.fragment.BookFragment
import per.goweii.wanandroid.feature.home.activity.UserPageActivity
import per.goweii.wanandroid.feature.home.fragment.HomeFragment
import per.goweii.wanandroid.feature.main.fragment.BookmarkFragment
import per.goweii.wanandroid.feature.main.fragment.MainFragment
import per.goweii.wanandroid.feature.mine.fragment.MineFragment
import per.goweii.wanandroid.feature.question.fragment.QuestionFragment
import per.goweii.wanandroid.feature.question.viewmodel.QuestionViewModel
import per.goweii.wanandroid.core.config.SettingUtils
import per.goweii.wanandroid.ui.widget.CollectView
import per.goweii.wanandroid.ui.widget.bottomdrawer.BottomDrawerLayout
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain

/** 读取真实问答列表，模拟跨页面收藏事件，不调用账号写接口。仅在联网冒烟验收时运行。 */
class QuestionTabSmokeTest {
    @Test
    fun realQuestionTab() = runBlocking {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("liveSmoke") == "true")
        val settings = SettingUtils.getInstance()
        val previous = settings.isShowQA
        settings.isShowQA = true
        try {
            val activity = launchTestMain()
            withContext(Dispatchers.Main) {
                try {
                    val main = activity.supportFragmentManager.fragments.filterIsInstance<MainFragment>().single()
                    val pager = main.requireView().findViewById<ViewPager2>(R.id.vp_tab)
                    val home = main.childFragmentManager.fragments.filterIsInstance<HomeFragment>().single()
                    val drawer = home.requireView().findViewById<BottomDrawerLayout>(R.id.dl)
                    val homeLayout = drawer.findViewById<SmartRefreshLayout>(R.id.srl)
                    assertTrue(!homeLayout.currentSnapshot().canStartLoadMore)
                    pager.setCurrentItem(2, false)
                    val question = main.childFragmentManager.fragments.filterIsInstance<QuestionFragment>().single()
                    val list = question.requireView().findViewById<RecyclerView>(R.id.rv)
                    val refresh = question.requireView().findViewById<SmartRefreshLayout>(R.id.srl)
                    val vm = ViewModelProvider(question)[QuestionViewModel::class.java]
                    withTimeout(20000) { while (!vm.uiState.value.hasLoadedOnce) delay(25) }
                    val first = vm.uiState.value
                    check(first.items.isNotEmpty()) { "No rows: ${first.initialError}" }
                    withTimeout(5000) { while (list.childCount == 0) delay(16) }
                    val article = first.items.first()
                    val heart = list.findViewHolderForAdapterPosition(0)!!.itemView.findViewById<CollectView>(R.id.cv_collect)
                    AppEventBus.tryPost(AppEvent.ArticleCollectChanged(article.id.toLong(), collected = true))
                    withTimeout(3000) { while (!heart.isChecked) delay(16) }
                    AppEventBus.tryPost(AppEvent.ArticleCollectChanged(article.id.toLong(), collected = false))
                    withTimeout(3000) { while (heart.isChecked) delay(16) }
                    assertTrue(refresh.autoRefresh())
                    withTimeout(20000) { while (!refresh.currentSnapshot().isFullyIdle) delay(16) }
                    val size = list.adapter!!.itemCount
                    list.scrollToPosition(size - 1)
                    delay(200)
                    val footer = refresh.getRefreshFooter()!!.getView()
                    val bar = main.requireView().findViewById<View>(R.id.fl_bottom_bar)
                    val screen = IntArray(2)
                    bar.getLocationOnScreen(screen)
                    val barTop = screen[1]
                    refresh.getLocationOnScreen(screen)
                    val footerBottom = screen[1] + footer.top
                    check(footerBottom <= barTop + 1) { "footer bottom $footerBottom > bar $barTop" }
                    if (refresh.currentSnapshot().canStartLoadMore) assertTrue(refresh.autoLoadMore())
                    withTimeout(20000) { while (list.adapter!!.itemCount <= size) delay(25) }
                    val tab = main.requireView().findViewById<ViewGroup>(R.id.ll_bottom_bar).getChildAt(2)
                    repeat(2) {
                        val now = SystemClock.uptimeMillis()
                        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                            val e = MotionEvent.obtain(now, SystemClock.uptimeMillis(), action, 5f, 5f, 0)
                            tab.dispatchTouchEvent(e)
                            e.recycle()
                        }
                        delay(70)
                    }
                    val manager = list.layoutManager as LinearLayoutManager
                    withTimeout(4000) { while (manager.findFirstVisibleItemPosition() != 0) delay(25) }
                    pager.setCurrentItem(4, false)
                    delay(150)
                    val mine = main.childFragmentManager.fragments.filterIsInstance<MineFragment>().single()
                    val mineLayout = mine.requireView().findViewById<SmartRefreshLayout>(R.id.srl)
                    assertTrue(!mineLayout.currentSnapshot().canStartLoadMore)
                    drag(mineLayout, down = true)
                    pager.setCurrentItem(0, false)
                    delay(400)
                    assertTrue(homeLayout.autoRefresh())
                    withTimeout(20000) { while (!homeLayout.currentSnapshot().isFullyIdle) delay(25) }
                    drag(homeLayout, down = true)
                    withTimeout(4000) { while (!drawer.isClosed()) delay(25) }
                    val book = home.childFragmentManager.fragments.filterIsInstance<BookFragment>().single()
                    val books = book.requireView().findViewById<RecyclerView>(R.id.rv)
                    books.scrollToPosition((books.adapter!!.itemCount - 1).coerceAtLeast(0))
                    delay(300)
                    drag(book.requireView().findViewById(R.id.srl), down = false)
                    withTimeout(4000) { while (!drawer.isOpened()) delay(25) }

                    // 旧书签页已没有主界面入口，单独挂载以验证拖动监听器。
                    val bookmark = BookmarkFragment()
                    activity.supportFragmentManager.beginTransaction()
                        .add(android.R.id.content, bookmark).commitNow()
                    delay(300)
                    val bookmarkLayout = bookmark.requireView().findViewById<SmartRefreshLayout>(R.id.srl)
                    assertTrue(!bookmarkLayout.currentSnapshot().canStartLoadMore)
                    drag(bookmarkLayout, down = false)
                    activity.supportFragmentManager.beginTransaction().remove(bookmark).commitNow()

                    val runner = InstrumentationRegistry.getInstrumentation()
                    val monitor = runner.addMonitor(UserPageActivity::class.java.name, null, false)
                    UserPageActivity.start(activity, article.userId)
                    val author = withContext(Dispatchers.IO) {
                        runner.waitForMonitorWithTimeout(monitor, 6000) as UserPageActivity
                    }
                    try {
                        val authorLayout = author.findViewById<SmartRefreshLayout>(R.id.srl)
                        assertTrue(!authorLayout.currentSnapshot().canStartLoadMore)
                        assertTrue(authorLayout.autoRefresh())
                        withTimeout(20000) { while (!authorLayout.currentSnapshot().isFullyIdle) delay(25) }
                    } finally {
                        author.finish()
                    }
                } finally {
                    activity.finish()
                }
            }
        } finally {
            settings.isShowQA = previous
        }
    }

    private suspend fun drag(view: View, down: Boolean) {
        val start = SystemClock.uptimeMillis()
        for (i in 0..20) {
            val action = when (i) {
                0 -> MotionEvent.ACTION_DOWN
                20 -> MotionEvent.ACTION_UP
                else -> MotionEvent.ACTION_MOVE
            }
            val y = (if (down) i else 20 - i) / 20f * view.height
            val event = MotionEvent.obtain(start, SystemClock.uptimeMillis(), action, view.width / 2f, y, 0)
            view.dispatchTouchEvent(event)
            event.recycle()
            delay(16)
        }
    }
}
