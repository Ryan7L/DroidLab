package per.goweii.wanandroid.ui

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.R
import per.goweii.wanandroid.feature.home.fragment.HomeFragment
import per.goweii.wanandroid.feature.main.fragment.MainFragment
import per.goweii.wanandroid.ui.widget.bottomdrawer.BottomDrawerLayout
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain

class MainTabLayoutTest {
    @Test
    fun tabBoundsAndSecondFloor() = runBlocking {
        val activity = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                val outer = activity.findViewById<ViewPager2>(R.id.vp)
                val outerRv = outer.getChildAt(0) as RecyclerView
                withTimeout(8000) {
                    while (!outer.isLaidOut || outerRv.childCount == 0 ||
                        activity.supportFragmentManager.fragments.none { it is MainFragment }
                    ) {
                        delay(16)
                    }
                }
                val main = activity.supportFragmentManager.fragments.filterIsInstance<MainFragment>().single()
                val pager = main.requireView().findViewById<ViewPager2>(R.id.vp_tab)
                val bar = main.requireView().findViewById<View>(R.id.fl_bottom_bar)
                val window = activity.window.decorView
                val safe = checkNotNull(ViewCompat.getRootWindowInsets(window)).getInsets(
                    WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
                )
                val location = IntArray(2)
                bar.getLocationInWindow(location)
                assertEquals(window.height - safe.bottom, location[1] + bar.height)
                val count = checkNotNull(pager.adapter).itemCount
                assertTrue(count in 4..5)
                for (index in count - 1 downTo 0) {
                    pager.setCurrentItem(index, false)
                    delay(100)
                    assertEquals(bar.top, pager.bottom)
                    assertEquals(0f, bar.translationY, 0.1f)
                }
                val home = main.childFragmentManager.fragments.filterIsInstance<HomeFragment>().single()
                val content = home.requireView()
                // 二楼 BookFragment 和首页共用 top_bar、srl ID，从抽屉所在分支取首页控件。
                val drawer = content.findViewById<BottomDrawerLayout>(R.id.dl)
                val top = (drawer.parent as View).findViewById<View>(R.id.top_bar)
                val refresh = drawer.findViewById<SmartRefreshLayout>(R.id.srl)
                assertEquals(safe.top, top.paddingTop)
                withTimeout(10000) { while (!refresh.currentSnapshot().isFullyIdle) delay(30) }
                // 切换 Tab 时首页会执行 300ms 的关闭二楼动画，等动画结束后再下拉。
                delay(450)
                val start = SystemClock.uptimeMillis()
                for (i in 0..20) {
                    val action = when (i) {
                        0 -> MotionEvent.ACTION_DOWN
                        20 -> MotionEvent.ACTION_UP
                        else -> MotionEvent.ACTION_MOVE
                    }
                    val event = MotionEvent.obtain(
                        start, SystemClock.uptimeMillis(), action,
                        refresh.width * 0.5f, refresh.height * (i / 20f), 0,
                    )
                    refresh.dispatchTouchEvent(event)
                    event.recycle()
                    delay(16)
                }
                fun geometry() = "drawer=" + drawer.dragView.top + "/" + drawer.height +
                    ", pager=" + pager.bottom + ", bar=" + bar.y + ", title=" + top.translationY +
                    ", state=" + refresh.currentSnapshot() + ", shown=" + refresh.isShown
                check(withTimeoutOrNull(5000) { while (!drawer.isClosed()) delay(16) } != null) {
                    "Opening second floor failed. " + geometry()
                }
                assertEquals(bar.bottom, pager.bottom)
                assertEquals(bar.height.toFloat(), bar.translationY, 0.1f)
                val handle = content.findViewById<View>(R.id.v_dl_content_handle)
                handle.getLocationInWindow(location)
                assertEquals(window.height - safe.bottom, location[1] + handle.height)
                content.findViewById<View>(R.id.v_dl_content_mask).performClick()
                check(withTimeoutOrNull(5000) {
                    while (!drawer.isOpened() || pager.bottom != bar.top) delay(16)
                } != null) { "Closing second floor failed. " + geometry() }
                assertEquals(0f, bar.translationY, 0.1f)
                outer.setCurrentItem(0, false)
                delay(100)
                assertEquals(window.height - safe.bottom, outer.height)
            } finally {
                activity.finish()
            }
        }
    }
}
