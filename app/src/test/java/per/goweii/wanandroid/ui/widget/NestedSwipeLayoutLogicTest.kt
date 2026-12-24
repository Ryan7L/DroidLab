package per.goweii.wanandroid.ui.widget

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import per.goweii.wanandroid.ui.widget.NestedSwipeLayout.RevealEdge

class NestedSwipeLayoutLogicTest {

    @Test
    fun `right edge closed allows left swipe and rejects right swipe`() {
        // 手指左滑：signedDx < 0，canScrollHorizontally(direction > 0)
        assertTrue(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 200, exposedWidth = 0, signedDx = -30f))
        assertTrue(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 0, direction = 1))

        // 手指右滑：关闭状态下不可消耗，交还给 ViewPager / SwipeBack
        assertFalse(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 200, exposedWidth = 0, signedDx = 30f))
        assertFalse(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 0, direction = -1))
    }

    @Test
    fun `right edge open allows right swipe and rejects further left swipe`() {
        assertFalse(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 200, exposedWidth = 200, signedDx = -30f))
        assertFalse(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 200, direction = 1))

        assertTrue(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 200, exposedWidth = 200, signedDx = 30f))
        assertTrue(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 200, direction = -1))
    }

    @Test
    fun `right edge partial open allows both directions`() {
        assertTrue(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 200, exposedWidth = 100, signedDx = -10f))
        assertTrue(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 200, exposedWidth = 100, signedDx = 10f))
        assertTrue(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 100, direction = 1))
        assertTrue(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 100, direction = -1))
    }

    @Test
    fun `left edge closed allows right swipe and rejects left swipe`() {
        assertTrue(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.LEFT, actionWidth = 200, exposedWidth = 0, signedDx = 30f))
        assertTrue(NestedSwipeLayout.canScrollHorizontally(RevealEdge.LEFT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 0, direction = -1))

        assertFalse(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.LEFT, actionWidth = 200, exposedWidth = 0, signedDx = -30f))
        assertFalse(NestedSwipeLayout.canScrollHorizontally(RevealEdge.LEFT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 0, direction = 1))
    }

    @Test
    fun `disabled or zero actionWidth never scrolls or drags`() {
        assertFalse(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 0, exposedWidth = 0, signedDx = -30f))
        assertFalse(NestedSwipeLayout.canStartHorizontalDrag(RevealEdge.RIGHT, actionWidth = 200, exposedWidth = 0, signedDx = 0f))
        assertFalse(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = false, actionWidth = 200, exposedWidth = 0, direction = 1))
        assertFalse(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 0, exposedWidth = 0, direction = 1))
        assertFalse(NestedSwipeLayout.canScrollHorizontally(RevealEdge.RIGHT, isSwipeEnabled = true, actionWidth = 200, exposedWidth = 0, direction = 0))
    }
}
