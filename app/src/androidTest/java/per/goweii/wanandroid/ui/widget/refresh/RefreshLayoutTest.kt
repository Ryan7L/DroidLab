package per.goweii.wanandroid.ui.widget.refresh

import android.os.ParcelFileDescriptor
import android.view.View
import android.widget.FrameLayout
import androidx.test.platform.app.InstrumentationRegistry
import com.scwang.smart.refresh.layout.SmartRefreshLayout
import com.scwang.smart.refresh.layout.ktx.PageResult
import com.scwang.smart.refresh.layout.ktx.bindPageRequests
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
import per.goweii.wanandroid.feature.main.activity.MainActivity

internal fun launchTestMain(): MainActivity {
    val runner = InstrumentationRegistry.getInstrumentation()
    // 通过系统启动应用的前台入口，避免部分系统拒绝测试进程从后台拉起 Activity。
    val name = MainActivity::class.java.name
    val monitor = runner.addMonitor(name, null, false)
    val command = "am start -W -n ${runner.targetContext.packageName}/$name"
    val result = ParcelFileDescriptor.AutoCloseInputStream(runner.uiAutomation.executeShellCommand(command))
        .bufferedReader().use { it.readText() }
    return checkNotNull(runner.waitForMonitorWithTimeout(monitor, 10000) as? MainActivity) { result }
}

class RefreshLayoutTest {
    @Test
    fun legacyDefaultsAndPageRetry() = runBlocking {
        val activity = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                val layout = SmartRefreshLayout(activity)
                layout.addView(FrameLayout(activity))
                activity.addContentView(layout, FrameLayout.LayoutParams(-1, -1))
                withTimeout(5000) { while (!layout.isLaidOut) delay(16) }
                assertTrue(layout.getRefreshHeader() is ShiciRefreshHeader)
                assertTrue(layout.getRefreshFooter() is DroidLabRefreshFooter)
                assertFalse(layout.currentSnapshot().canStartLoadMore)

                var attempts = 0
                layout.setEnableLoadMore(true)
                layout.bindPageRequests(activity) { request ->
                    when {
                        request.isRefresh -> PageResult.Success(hasMore = true)
                        ++attempts == 1 -> PageResult.Failure()
                        else -> PageResult.Success(hasMore = false)
                    }
                }
                assertTrue(layout.autoLoadMore())
                val retry = layout.findViewById<View>(R.id.load_more_load_fail_view)
                withTimeout(5000) { while (!retry.isShown) delay(16) }
                assertTrue(retry.performClick())
                withTimeout(6000) { while (!layout.currentSnapshot().hasNoMoreData) delay(16) }
                assertEquals(2, attempts)
                assertFalse(layout.autoLoadMore())
                assertTrue(layout.findViewById<View>(R.id.load_more_load_end_view).isShown)
                withTimeout(5000) { while (!layout.currentSnapshot().canStartRefresh) delay(16) }
                assertTrue(layout.autoRefresh())
                withTimeout(5000) { while (!layout.currentSnapshot().canStartLoadMore) delay(16) }
            } finally {
                activity.finish()
            }
        }
    }
}
