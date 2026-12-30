package per.goweii.wanandroid.feature.question

import android.app.Activity
import android.view.ContextThemeWrapper
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.platform.app.InstrumentationRegistry
import androidx.viewpager2.widget.ViewPager2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R
import per.goweii.wanandroid.domain.model.wan.ArticleModel
import per.goweii.wanandroid.domain.model.wan.ChapterModel
import per.goweii.wanandroid.feature.home.activity.SearchActivity
import per.goweii.wanandroid.feature.knowledge.activity.KnowledgeArticleActivity
import per.goweii.wanandroid.ui.adapter.ArticleAdapter
import per.goweii.wanandroid.feature.main.fragment.KnowledgeNavigationFragment
import per.goweii.wanandroid.feature.main.fragment.MainFragment
import per.goweii.wanandroid.feature.question.adapter.QuestionAdapter
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain
import kotlin.math.abs

/** 模拟收藏状态和分类数据，不发起真实收藏或提交搜索。 */
class QuestionNavigationMotionTest {
    @Test
    fun navigationIndicatorReversesWithPager() = withPage {
        val host = (this as androidx.fragment.app.FragmentActivity).supportFragmentManager.fragments
            .filterIsInstance<MainFragment>().single()
        val tabs = host.requireView().findViewById<ViewPager2>(R.id.vp_tab)
        tabs.setCurrentItem(checkNotNull(tabs.adapter).itemCount - 2, false)
        fun page() = host.childFragmentManager.fragments.filterIsInstance<KnowledgeNavigationFragment>()
            .firstOrNull()?.view
        await { page()?.isShown == true }
        val root = checkNotNull(page())
        val pager = root.findViewById<ViewPager2>(R.id.vp)
        val slider = root.findViewById<View>(R.id.v_seg_indicator)
        await { slider.width > 0 && pager.width > 0 }
        val errors = mutableListOf<Float>()
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                errors += abs(abs(slider.translationX) - slider.width * (position + positionOffset))
            }
        }
        pager.registerOnPageChangeCallback(callback)
        try {
            root.findViewById<View>(R.id.tv_tab_knowledge).performClick()
            if (!UiMotion(this).enabled) assertEquals(slider.width.toFloat(), abs(slider.translationX), 1f)
            delay(60)
            root.findViewById<View>(R.id.tv_tab_navi).performClick()
            await { pager.scrollState == ViewPager2.SCROLL_STATE_IDLE && pager.currentItem == 0 }
            assertTrue(errors.all { it <= 1f })
            assertEquals(0f, slider.translationX, 1f)
            assertEquals(1f, slider.scaleX, 0.001f)
        } finally {
            pager.unregisterOnPageChangeCallback(callback)
        }
    }

    @Test
    fun chapterStripTracksPartialSwipeAndFarJump() = withPage(KnowledgeArticleActivity::class.java) {
        val pager = findViewById<ViewPager2>(R.id.vp)
        val row = findViewById<ViewGroup>(R.id.ll_chips)
        val strip = findViewById<HorizontalScrollView>(R.id.hsv_chips)
        fun chip(i: Int) = row.getChildAt(i) as TextView
        fun center(i: Int) = (chip(i).left + chip(i).width / 2 - strip.width / 2)
            .coerceIn(0, (row.width - strip.width).coerceAtLeast(0))
        await { row.width > strip.width && pager.width > 0 && chip(4).isSelected }
        assertEquals(center(4), strip.scrollX)
        val widths = List(row.childCount) { chip(it).width }
        val full = chip(4).paint.strokeWidth
        assertTrue(full > 0f)
        assertTrue(pager.beginFakeDrag())
        try {
            val direction = if (pager.layoutDirection == View.LAYOUT_DIRECTION_RTL) 1 else -1
            pager.fakeDragBy(direction * pager.width * 0.35f)
            await { chip(5).paint.strokeWidth > 0f }
            assertEquals(0.35f, chip(5).paint.strokeWidth / full, 0.02f)
            assertEquals(0.65f, chip(4).paint.strokeWidth / full, 0.02f)
            assertEquals(center(4) * 0.65f + center(5) * 0.35f, strip.scrollX.toFloat(), 2f)
        } finally {
            pager.endFakeDrag()
        }
        await { pager.scrollState == ViewPager2.SCROLL_STATE_IDLE }
        chip(10).performClick()
        assertEquals(10, pager.currentItem)
        if (!UiMotion(this).enabled) assertEquals(1f, pager.alpha, 0f)
        chip(1).performClick()
        chip(2).performClick()
        await { pager.currentItem == 2 && pager.scrollState == ViewPager2.SCROLL_STATE_IDLE && pager.alpha == 1f }
        assertEquals(center(2), strip.scrollX)
        assertEquals(listOf(2), widths.indices.filter { chip(it).isSelected })
        assertEquals(widths, List(row.childCount) { chip(it).width })
    }

    @Test
    fun pendingRollbackAndRebindKeepBothCardsStable() = withPage {
        val ctx = ContextThemeWrapper(this, R.style.AppTheme_Normal)
        val list = RecyclerView(ctx).apply {
            layoutManager = LinearLayoutManager(ctx)
            itemAnimator = null
        }
        addContentView(list, FrameLayout.LayoutParams(-1, -1))
        val questions = QuestionAdapter { _, _ -> error("Unexpected request") }
        val articles = ArticleAdapter { _, _ -> error("Unexpected request") }
        for (isQuestion in listOf(true, false)) {
            list.adapter = if (isQuestion) questions else articles
            val item = ArticleModel(id = 27, title = "Local sample")
            fun submit(article: ArticleModel, pending: Map<Int, Boolean> = emptyMap()) {
                if (isQuestion) questions.submitArticles(listOf(article), pending)
                else articles.submitArticles(listOf(article), pending)
            }
            submit(item)
            await { list.findViewHolderForAdapterPosition(0) != null }
            val row = checkNotNull(list.findViewHolderForAdapterPosition(0)).itemView
            val button = row.findViewById<View>(R.id.btn_collect)
            val height = row.height
            submit(item, mapOf(item.id to true))
            await { !button.isEnabled && button.alpha == 0.56f }
            assertFalse(button.isSelected)
            submit(item)
            await { button.isEnabled && button.alpha == 1f }
            assertFalse(button.isSelected)
            submit(item.copy(isCollect = true))
            await { button.isSelected }
            assertEquals(height, row.height)
            submit(item.copy(id = 28))
            await { list.findViewHolderForAdapterPosition(0)?.itemView
                ?.findViewById<View>(R.id.btn_collect)?.isSelected == false }
        }
        list.adapter = null
    }

    @Test
    fun searchClearReversesWithoutResizingEditor() = withPage(SearchActivity::class.java) {
        val input = findViewById<EditText>(R.id.et_search)
        val clear = findViewById<View>(R.id.aiv_clear)
        val width = input.width
        input.setText("sample")
        delay(35)
        input.text.clear()
        input.setText("sample2")
        await { clear.isVisible && clear.alpha == 0.8f && clear.isEnabled }
        assertEquals(width, input.width)
        clear.performClick()
        await { !clear.isVisible && input.text.isEmpty() }
        assertEquals(width, input.width)
    }

    private fun withPage(type: Class<out Activity>? = null, block: suspend Activity.() -> Unit) = runBlocking {
        val runner = InstrumentationRegistry.getInstrumentation()
        val main = launchTestMain()
        val monitor = type?.let { runner.addMonitor(it.name, null, false) }
        try {
            val page = if (monitor == null) main else {
                withContext(Dispatchers.Main) {
                    if (type == SearchActivity::class.java) SearchActivity.start(main)
                    else {
                        val tabs = List(12) { ChapterModel(id = -10 - it, name = "Tab $it " + "abc".repeat(it % 3)) }
                        KnowledgeArticleActivity.start(main, ChapterModel(name = "Test", children = tabs), 4)
                    }
                }
                checkNotNull(runner.waitForMonitorWithTimeout(monitor, 15000))
            }
            withContext(Dispatchers.Main) {
                try {
                    await { page.hasWindowFocus() && page.window.decorView.isLaidOut }
                    page.block()
                } finally {
                    if (page !== main) page.finish()
                }
            }
        } finally {
            monitor?.let { runner.removeMonitor(it) }
            withContext(Dispatchers.Main) { main.finish() }
        }
    }

    private suspend fun await(condition: () -> Boolean) = withTimeout(12000) {
        while (!condition()) delay(16)
    }
}
