package per.goweii.wanandroid.core.ui

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.FrameLayout
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.hjq.bar.TitleBar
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
        val headerHeight = context.resources.getDimensionPixelSize(R.dimen.action_bar_height)
        val tabHeight = context.resources.getDimensionPixelSize(R.dimen.bottom_bar_height)
        val host = ActivityMainBinding.inflate(inflater)
        val tabs = FragmentMainBinding.inflate(inflater)
        EdgeToEdgeUtils.applyContentInsets(host.root)
        val parent = FrameLayout(context)
        val question = inflater.inflate(R.layout.fragment_question, parent, false)
        val top = question.findViewById<View>(R.id.top_bar)
        val title = question.findViewById<TitleBar>(R.id.abc)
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
            assertEquals(headerHeight, title.height)
            assertEquals(headerHeight + 80, top.height)
            assertEquals(0, title.leftView.width)
            assertEquals(0, question.findViewById<View>(R.id.rv).paddingBottom)
            assertTrue(refresh.height > 0)
            assertEquals(tabs.flBottomBar.top, top.height + refresh.height)
        }
    }

    @Test
    fun titleActionsAndCustomHeaders() = runner.runOnMainSync {
        val context = ContextThemeWrapper(runner.targetContext, R.style.AppTheme_Normal)
        val inflater = LayoutInflater.from(context)
        val headerHeight = context.resources.getDimensionPixelSize(R.dimen.action_bar_height)
        val parent = FrameLayout(context)
        val cases = listOf(
            R.layout.activity_setting,
            R.layout.activity_read_record,
            R.layout.activity_coin,
            R.layout.activity_message,
            R.layout.activity_search,
            R.layout.activity_web,
            R.layout.fragment_home,
            R.layout.fragment_user_article,
            R.layout.fragment_knowledge_navigation,
            R.layout.fragment_mine,
            R.layout.fragment_explore,
        )
        for (layout in cases) {
            val page = inflater.inflate(layout, parent, false)
            val top = page.findViewById<View>(R.id.top_bar)
            ViewCompat.dispatchApplyWindowInsets(top, bars(48))
            page.layoutAt(1080, 2400)
            assertEquals(context.resources.getResourceEntryName(layout), 80 + headerHeight, top.height)
            when (layout) {
                R.layout.activity_setting, R.layout.activity_read_record, R.layout.fragment_home -> {
                    val bar = page.findViewById<TitleBar>(R.id.abc)
                    assertTrue(kotlin.math.abs(headerHeight - bar.leftView.width) <= 2)
                    assertTrue(bar.titleView.text.isNotEmpty())
                    if (layout != R.layout.activity_setting) assertTrue(bar.rightView.width > 0)
                }
                R.layout.activity_web -> {
                    for (id in listOf(R.id.iv_back, R.id.iv_menu, R.id.iv_forward)) {
                        val button = page.findViewById<View>(id)
                        assertTrue(button.width > 0)
                        assertEquals(button.height, button.width)
                    }
                }
            }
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
