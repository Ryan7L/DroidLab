package per.goweii.wanandroid.ui

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R
import per.goweii.wanandroid.core.util.EdgeToEdgeUtils
import per.goweii.wanandroid.databinding.ActivityMainBinding
import per.goweii.wanandroid.databinding.FragmentMainBinding

class EdgeToEdgeLayoutTest {
    private val runner = InstrumentationRegistry.getInstrumentation()

    private fun View.layoutAt(width: Int, height: Int) {
        measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, width, height)
    }

    private fun bars(bottom: Int, keyboard: Int = 0) = WindowInsetsCompat.Builder()
        .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 80, 0, 0))
        .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, bottom))
        .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboard))
        .build()

    @Test
    fun titleHeightAndTabViewport() = runner.runOnMainSync {
        val context = ContextThemeWrapper(runner.targetContext, R.style.AppTheme_Normal)
        val inflater = LayoutInflater.from(context)
        val m3BarHeight = (56 * context.resources.displayMetrics.density).toInt()
        val tabHeight = context.resources.getDimensionPixelSize(R.dimen.bottom_bar_height)
        val host = ActivityMainBinding.inflate(inflater)
        val tabs = FragmentMainBinding.inflate(inflater)
        EdgeToEdgeUtils.applyContentInsets(host.root)
        val parent = FrameLayout(context)
        val question = inflater.inflate(R.layout.fragment_question, parent, false)
        val top = question.findViewById<View>(R.id.top_bar)
        val refresh = question.findViewById<View>(R.id.srl)
        for (bottom in listOf(48, 144, 0, 48)) {
            ViewCompat.dispatchApplyWindowInsets(host.root, bars(bottom))
            host.root.layoutAt(1080, 2400)
            assertEquals(2400 - bottom, host.vp.height)
            tabs.root.layoutAt(1080, host.vp.height)
            assertEquals(host.vp.height - tabHeight, tabs.vpTab.height)
            assertEquals(tabs.flBottomBar.top, tabs.vpTab.bottom)
            ViewCompat.dispatchApplyWindowInsets(top, bars(bottom))
            question.layoutAt(1080, tabs.vpTab.height)
            assertTrue(kotlin.math.abs((80 + m3BarHeight) - top.height) <= 12)
            assertTrue(refresh.height > 0)
            assertEquals(tabs.flBottomBar.top, top.height + refresh.height)
        }
    }

    @Test
    fun titleActionsAndCustomHeaders() = runner.runOnMainSync {
        val m3Context = ContextThemeWrapper(runner.targetContext, R.style.AppTheme_Normal)
        val m3Inflater = LayoutInflater.from(m3Context)
        val parent = FrameLayout(m3Context)
        val m3BarHeight = (56 * m3Context.resources.displayMetrics.density).toInt()
        val m3Cases = listOf(
            R.layout.activity_setting to R.id.top_bar_setting,
            R.layout.activity_list_page to R.id.top_bar,
            R.layout.activity_coin to R.id.top_bar,
            R.layout.fragment_mine to R.id.top_bar_mine,
            R.layout.fragment_home to R.id.top_bar,
            R.layout.fragment_explore to R.id.top_bar,
            R.layout.fragment_book to R.id.top_bar,
            R.layout.activity_book_detail to R.id.top_bar,
            R.layout.activity_search to R.id.top_bar,
            R.layout.activity_scan to R.id.top_bar,
            R.layout.activity_crash to R.id.top_bar,
            R.layout.fragment_square to R.id.top_bar,
            R.layout.fragment_question to R.id.top_bar,
            R.layout.fragment_knowledge_navigation to R.id.top_bar,
            R.layout.activity_knowledge_article to R.id.top_bar,
        )
        for ((layout, topBarId) in m3Cases) {
            val page = m3Inflater.inflate(layout, parent, false)
            val top = page.findViewById<View>(topBarId)
            ViewCompat.dispatchApplyWindowInsets(top, bars(48))
            page.layoutAt(1080, 2400)
            assertTrue(
                m3Context.resources.getResourceEntryName(layout),
                kotlin.math.abs((80 + m3BarHeight) - top.height) <= 12,
            )
        }

        val m3MainTabs = m3Inflater.inflate(R.layout.fragment_main, parent, false)
        val m3TabHeight = m3Context.resources.getDimensionPixelSize(R.dimen.bottom_bar_height)
        m3MainTabs.layoutAt(1080, 2200)
        assertEquals(2200 - m3TabHeight, m3MainTabs.findViewById<View>(R.id.vp_tab).height)
        assertEquals(
            m3MainTabs.findViewById<View>(R.id.fl_bottom_bar).top,
            m3MainTabs.findViewById<View>(R.id.vp_tab).bottom,
        )

        val readerPage = m3Inflater.inflate(R.layout.activity_reader, parent, false)
        readerPage.layoutAt(1080, 2400)
        assertEquals(2400, readerPage.findViewById<View>(R.id.ntsl).height)
        assertTrue(readerPage.findViewById<View>(R.id.pb).width > 0)

        val webPage = m3Inflater.inflate(R.layout.activity_web, parent, false)
        val webTop = webPage.findViewById<View>(R.id.top_bar)
        ViewCompat.dispatchApplyWindowInsets(webTop, bars(48))
        webPage.layoutAt(1080, 2400)
        assertTrue(kotlin.math.abs((80 + m3BarHeight) - webTop.height) <= 12)
        for (id in listOf(R.id.iv_top_back, R.id.iv_menu, R.id.iv_back, R.id.iv_forward, R.id.iv_copy_pwd, R.id.iv_browser)) {
            val button = webPage.findViewById<View>(id)
            assertTrue(button.width > 0)
            assertTrue(button.height > 0)
        }
    }

    @Test
    fun keyboardDoesNotStackWithNavigationBar() = runner.runOnMainSync {
        val root = FrameLayout(runner.targetContext)
        root.setPadding(0, 0, 0, 10)
        EdgeToEdgeUtils.applyContentInsets(root, includeIme = true)
        ViewCompat.dispatchApplyWindowInsets(root, bars(100, 800))
        assertEquals(810, root.paddingBottom)
        ViewCompat.dispatchApplyWindowInsets(root, bars(100))
        assertEquals(110, root.paddingBottom)
    }
}
