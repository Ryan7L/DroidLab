package per.goweii.wanandroid.ui.widget

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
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
import per.goweii.wanandroid.ui.widget.refresh.launchTestMain

class NestedSwipeLayoutTest {

    @Test
    fun collectionLinkItemPreservesContentMarginAndCoordinatesSwipeGroup() = runBlocking {
        val activity = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                val container = LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                }
                val m3Context = ContextThemeWrapper(activity, R.style.AppTheme_Normal)
                val inflater = LayoutInflater.from(m3Context)
                val row1 = inflater.inflate(R.layout.item_collection_link, container, false) as NestedSwipeLayout
                val row2 = inflater.inflate(R.layout.item_collection_link, container, false) as NestedSwipeLayout
                val group = SwipeGroup()
                row1.swipeGroup = group
                row2.swipeGroup = group
                container.addView(row1)
                container.addView(row2)
                activity.addContentView(container, FrameLayout.LayoutParams(-1, -2))

                withTimeout(5000) { while (!row1.isLaidOut || !row2.isLaidOut) delay(16) }

                val action = row1.getChildAt(0)
                val content = row1.getChildAt(1)
                val contentLp = content.layoutParams as ViewGroup.MarginLayoutParams
                // 新卡片有水平外边距，展开距离以关闭位置为起点。
                val closedLeft = row1.paddingLeft + contentLp.leftMargin
                assertEquals(closedLeft, content.left)
                assertTrue(contentLp.bottomMargin > 0)
                assertEquals(content.height + contentLp.topMargin + contentLp.bottomMargin, row1.height)
                assertTrue(action.width > 0)

                assertTrue(row1.canScrollHorizontally(1))
                assertFalse(row1.canScrollHorizontally(-1))

                row1.open(smooth = false)
                assertTrue(row1.isOpen)
                assertFalse(row1.canScrollHorizontally(1))
                assertTrue(row1.canScrollHorizontally(-1))
                assertEquals(closedLeft - action.width, content.left)
                assertEquals(action.left, content.right)

                row2.open(smooth = false)
                assertTrue(row2.isOpen)
                assertFalse(row1.isOpen)

                row2.close(smooth = false)
                assertFalse(row2.isOpen)
                assertEquals(closedLeft, row2.getChildAt(1).left)
                row2.open(smooth = true)
                withTimeout(5000) { while (!row2.isOpen) delay(16) }
                assertEquals(row2.getChildAt(0).left, row2.getChildAt(1).right)
                row2.close(smooth = false)
                assertEquals(closedLeft, row2.getChildAt(1).left)
            } finally {
                activity.finish()
            }
        }
    }

    @Test
    fun verticalTwoPageLayoutTogglesBetweenPrimaryAndSecondaryPages() = runBlocking {
        val activity = launchTestMain()
        withContext(Dispatchers.Main) {
            try {
                val twoPage = VerticalTwoPageLayout(activity)
                val secondary = View(activity)
                val primary = View(activity)
                twoPage.addView(secondary)
                twoPage.addView(primary)
                activity.addContentView(twoPage, FrameLayout.LayoutParams(-1, -1))

                withTimeout(5000) { while (!twoPage.isLaidOut || twoPage.height == 0) delay(16) }

                assertFalse(twoPage.isSecondPageOpen)
                assertEquals(0, primary.top)
                assertEquals(twoPage.height, secondary.top)

                twoPage.openSecondPage(smooth = false)
                assertTrue(twoPage.isSecondPageOpen)
                assertEquals(-twoPage.height, primary.top)
                assertEquals(0, secondary.top)

                twoPage.closeSecondPage(smooth = false)
                assertFalse(twoPage.isSecondPageOpen)
                assertEquals(0, primary.top)
                assertEquals(twoPage.height, secondary.top)
            } finally {
                activity.finish()
            }
        }
    }
}
