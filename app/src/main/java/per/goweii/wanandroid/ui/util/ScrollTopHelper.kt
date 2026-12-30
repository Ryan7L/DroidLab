package per.goweii.wanandroid.ui.util

import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import per.goweii.wanandroid.ui.motion.UiMotion

/**
 * RecyclerView 回到顶部工具（原 `ScrollTopHelper.java` 的 Kotlin 化）。
 */
object ScrollTopHelper {
    @JvmStatic
    fun smoothScrollTop(rv: RecyclerView?) {
        if (rv != null) {
            if (!UiMotion(rv.context).enabled) {
                rv.stopScroll()
                rv.scrollToPosition(0)
                return
            }
            val layoutManager = rv.layoutManager
            if (layoutManager is LinearLayoutManager) {
                val first = layoutManager.findFirstVisibleItemPosition()
                val last = layoutManager.findLastVisibleItemPosition()
                val visibleCount = last - first + 1
                val scrollIndex = visibleCount * 2 - 1
                if (first > scrollIndex) {
                    rv.scrollToPosition(scrollIndex)
                }
            }
            rv.smoothScrollToPosition(0)
        }
    }

    interface ScrollTop {
        fun scrollTop()
    }
}
