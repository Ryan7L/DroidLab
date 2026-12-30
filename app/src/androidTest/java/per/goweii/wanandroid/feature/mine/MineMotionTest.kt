package per.goweii.wanandroid.feature.mine

import android.app.Activity
import android.content.Intent
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.test.platform.app.InstrumentationRegistry
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R
import per.goweii.wanandroid.feature.main.activity.ShareArticleActivity
import per.goweii.wanandroid.feature.mine.activity.CoinActivity
import per.goweii.wanandroid.feature.mine.activity.CollectionActivity
import per.goweii.wanandroid.feature.mine.activity.HostInterceptActivity
import per.goweii.wanandroid.feature.mine.activity.MessageActivity
import per.goweii.wanandroid.feature.mine.activity.MyShareActivity
import per.goweii.wanandroid.feature.mine.dialog.AddHostDialog
import per.goweii.wanandroid.ui.motion.UiMotion
import per.goweii.wanandroid.ui.state.MultiStateView
import per.goweii.wanandroid.ui.widget.MotionActionButton
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain
import kotlin.math.abs

/** 不提交账号、收藏或分享。可在默认、慢放和关闭动画下重复执行。 */
class MineMotionTest {
    @Test
    fun mineTabSkipsIntermediatePagesAndRestoresPress() = withPage(null) {
        val pager = findViewById<ViewPager2>(R.id.vp_tab)
        val tabs = findViewById<ViewGroup>(R.id.ll_bottom_bar)
        await { tabs.childCount > 1 && tabs.width > 0 }
        val last = tabs.childCount - 1
        pager.setCurrentItem(0, false)
        await { pager.currentItem == 0 && pager.scrollState == ViewPager2.SCROLL_STATE_IDLE }
        val visited = mutableListOf<Int>()
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) { visited += position }
        }
        pager.registerOnPageChangeCallback(callback)
        try {
            val tab = tabs.getChildAt(last)
            val time = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(time, time, action, 10f, 10f, 0)
                tab.dispatchTouchEvent(event)
                event.recycle()
            }
            await { pager.currentItem == last && pager.alpha == 1f }
            assertTrue(visited.none { it in 1 until last })
            val tile = findViewById<View>(R.id.ll_coin)
            tile.isPressed = true
            delay(60)
            tile.isPressed = false
            await { tile.scaleX == 1f && tile.scaleY == 1f }
        } finally {
            pager.unregisterOnPageChangeCallback(callback)
        }
    }

    @Test
    fun messageIndicatorTracksPagerWithoutJumpingAhead() = withPage(MessageActivity::class.java) {
        val pager = findViewById<ViewPager2>(R.id.vp)
        val indicator = findViewById<View>(R.id.v_seg_indicator)
        await { indicator.width > 0 && pager.width > 0 }
        val errors = mutableListOf<Float>()
        val callback = object : ViewPager2.OnPageChangeCallback() {
            override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                val expected = (position + positionOffset) * indicator.width
                errors += abs(abs(indicator.translationX) - expected)
            }
        }
        pager.registerOnPageChangeCallback(callback)
        try {
            val animate = UiMotion(this).enabled
            findViewById<View>(R.id.tv_tab_readed).performClick()
            if (animate) {
                assertEquals(0f, indicator.translationX, 1f)
                await { errors.isNotEmpty() }
            } else {
                // 直接定位不保证分发中间滚动帧，两次点击都必须同步落位。
                assertEquals(1, pager.currentItem)
                assertEquals(indicator.width.toFloat(), abs(indicator.translationX), 1f)
            }
            findViewById<View>(R.id.tv_tab_unread).performClick()
            if (animate) await { pager.scrollState == ViewPager2.SCROLL_STATE_IDLE }
            assertEquals(0, pager.currentItem)
            assertTrue("indicator errors in px: $errors", errors.all { it <= 1f })
            assertEquals(0f, indicator.translationX, 1f)
        } finally {
            pager.unregisterOnPageChangeCallback(callback)
        }
    }

    @Test
    fun collectionChipAndPageSettleTogether() = withPage(CollectionActivity::class.java) {
        val pager = findViewById<ViewPager2>(R.id.vp)
        val link = findViewById<View>(R.id.chip_link)
        val article = findViewById<View>(R.id.chip_article)
        link.performClick()
        await { pager.currentItem == 1 && pager.scrollState == ViewPager2.SCROLL_STATE_IDLE && link.isSelected }
        assertTrue(!article.isSelected)
        article.performClick()
        await { pager.currentItem == 0 && article.isSelected && !link.isSelected }
    }

    @Test
    fun rankReversalSettlesContentAndIndicator() = withPage(CoinActivity::class.java) {
        val indicator = findViewById<View>(R.id.v_seg_indicator)
        val list = findViewById<MultiStateView>(R.id.msv)
        val rank = findViewById<View>(R.id.tv_tab_rank)
        val record = findViewById<View>(R.id.tv_tab_record)
        await { indicator.width > 0 }
        record.performClick()
        delay(60)
        rank.performClick()
        delay(40)
        record.performClick()
        await { record.isSelected && abs(indicator.translationX) == indicator.width.toFloat() && indicator.scaleX == 1f }
        assertEquals(1f, list.alpha, 0f)
        assertEquals(0f, list.translationX, 0f)
        rank.performClick()
        await { rank.isSelected && indicator.translationX == 0f && indicator.scaleX == 1f }
    }

    @Test
    fun filterReversalKeepsChipWidths() = withPage(MyShareActivity::class.java) {
        val chips = listOf(R.id.chip_all, R.id.chip_passed, R.id.chip_pending).map { findViewById<View>(it) }
        await { chips.all { it.width > 0 } }
        val widths = chips.map { it.width }
        chips[2].performClick()
        delay(45)
        chips[1].performClick()
        await { chips.map { it.isSelected } == listOf(false, true, false) }
        assertEquals(widths, chips.map { it.width })
    }

    @Test
    fun hostEditorCanDismissWhileFocusing() = withPage(HostInterceptActivity::class.java) {
        val fragments = (this as HostInterceptActivity).supportFragmentManager
        findViewById<View>(R.id.btn_action).performClick()
        await { fragments.fragments.filterIsInstance<AddHostDialog>().firstOrNull()?.view?.isLaidOut == true }
        val sheet = fragments.fragments.filterIsInstance<AddHostDialog>().first()
        val editor = sheet.requireView().findViewById<TextInputLayout>(R.id.til_host)
        editor.editText!!.requestFocus()
        await { editor.hasFocus() }
        sheet.requireView().findViewById<View>(R.id.dialog_add_host_tv_no).performClick()
        await { sheet.view == null && hasWindowFocus() }
    }

    @Test
    fun emptyShareStaysEditable() = withPage(ShareArticleActivity::class.java) {
        val submit = findViewById<MotionActionButton>(R.id.tv_share)
        val title = findViewById<TextInputLayout>(R.id.til_title)
        title.editText!!.text?.clear()
        submit.performClick()
        await { title.editText!!.hasFocus() && title.translationX == 0f && !title.error.isNullOrBlank() }
        assertTrue(submit.isEnabled)
        assertEquals(MotionActionButton.State.IDLE, submit.actionState)
    }

    private fun withPage(type: Class<out Activity>?, block: suspend Activity.() -> Unit) = runBlocking {
        val runner = InstrumentationRegistry.getInstrumentation()
        val main = launchTestMain()
        val monitor = type?.let { runner.addMonitor(it.name, null, false) }
        try {
            val page = if (monitor == null) main else {
                withContext(Dispatchers.Main) { main.startActivity(Intent(main, type)) }
                checkNotNull(runner.waitForMonitorWithTimeout(monitor, 10000))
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

    private suspend fun await(condition: () -> Boolean) = withTimeout(8000) {
        while (!condition()) delay(16)
    }
}
